package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.build.TriggerFrequency;
import com.misterblusky9.suityourself.build.Triggers;
import com.simibubi.create.Create;
import com.simibubi.create.content.redstone.link.IRedstoneLinkable;
import com.simibubi.create.content.redstone.link.RedstoneLinkNetworkHandler.Frequency;
import net.createmod.catnip.data.Couple;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class TriggerLinks {
    private static final int STRENGTH = 15;
    private static final int REFRESH_TICKS = 5;
    private static final Map<Triggers.Key, Transmitter> TRANSMITTERS = new HashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(TriggerLinks::onServerTick);
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent event) -> TRANSMITTERS.clear());
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        Set<Triggers.Key> keys = new HashSet<>(TRANSMITTERS.keySet());
        keys.addAll(Triggers.firing());
        for (Triggers.Key key : keys) {
            ServerPlayer player = key.player();
            Couple<Frequency> frequency = Triggers.firing(key) ? frequency(key) : null;
            Transmitter transmitter = TRANSMITTERS.get(key);
            if (transmitter != null && (!transmitter.frequency.equals(frequency) || transmitter.level != player.serverLevel())) {
                TRANSMITTERS.remove(key);
                transmitter.on = false;
                Create.REDSTONE_LINK_NETWORK_HANDLER.removeFromNetwork(transmitter.level, transmitter);
                transmitter = null;
            }
            if (frequency == null) continue;
            if (transmitter == null) {
                transmitter = new Transmitter(player, frequency);
                TRANSMITTERS.put(key, transmitter);
                Create.REDSTONE_LINK_NETWORK_HANDLER.addToNetwork(transmitter.level, transmitter);
            } else if (player.server.getTickCount() % REFRESH_TICKS == 0) {
                Create.REDSTONE_LINK_NETWORK_HANDLER.updateNetworkOf(transmitter.level, transmitter);
            }
        }
    }

    private static Couple<Frequency> frequency(Triggers.Key key) {
        ServerPlayer player = key.player();
        int link = key.use() ? TriggerFrequency.LINK : 0;
        List<ItemStack> items = TriggerFrequency.of(key.stack(), player.registryAccess())
                .subList(link, link + TriggerFrequency.LINK);
        if (items.get(0).isEmpty() && items.get(1).isEmpty()) return null;
        return Couple.create(Frequency.of(items.get(0)), Frequency.of(items.get(1)));
    }

    private static final class Transmitter implements IRedstoneLinkable {
        private final ServerPlayer player;
        private final ServerLevel level;
        private final Couple<Frequency> frequency;
        private boolean on = true;

        private Transmitter(ServerPlayer player, Couple<Frequency> frequency) {
            this.player = player;
            this.level = player.serverLevel();
            this.frequency = frequency;
        }

        @Override
        public int getTransmittedStrength() {
            return on ? STRENGTH : 0;
        }

        @Override
        public void setReceivedStrength(int power) {}

        @Override
        public boolean isListening() {
            return false;
        }

        @Override
        public boolean isAlive() {
            return on;
        }

        @Override
        public Couple<Frequency> getNetworkKey() {
            return frequency;
        }

        @Override
        public BlockPos getLocation() {
            return player.blockPosition();
        }
    }

    private TriggerLinks() {}
}
