package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.network.TriggerPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class Triggers {
    public static final int TAP = 4;
    private static final Map<Key, Pull> PULLS = new HashMap<>();

    public record Key(ServerPlayer player, boolean use, InteractionHand hand) {
        public ItemStack stack() {
            return player.getItemInHand(hand);
        }
    }

    private record Pull(int slot, int fired, boolean down) {}

    public static boolean has(ItemStack stack) {
        Handle handle = Handle.of(stack);
        return handle != null && handle.triggers()
                && (handle.kind() != PieceKind.TOOL || Pieces.mounted(stack, Bone.TOOL_HARD_POINT));
    }

    public static boolean uses(ItemStack stack) {
        Handle handle = Handle.of(stack);
        return handle != null && handle.shields();
    }

    public static boolean live(LivingEntity entity, InteractionHand hand) {
        ItemStack stack = entity.getItemInHand(hand);
        return has(stack) && (hand == InteractionHand.MAIN_HAND || Handle.of(stack).aimed());
    }

    public static boolean usable(LivingEntity entity) {
        return entity.isAlive() && !entity.isSpectator()
                && (live(entity, InteractionHand.MAIN_HAND) || live(entity, InteractionHand.OFF_HAND));
    }

    public static void pull(ServerPlayer player, boolean down) {
        for (InteractionHand hand : InteractionHand.values()) pull(new Key(player, false, hand), down);
    }

    public static void raise(ServerPlayer player, InteractionHand hand) {
        pull(new Key(player, true, hand), true);
    }

    private static boolean ready(Key key) {
        return key.player().isAlive() && !key.player().isSpectator()
                && (key.use() ? uses(key.stack()) : live(key.player(), key.hand()));
    }

    private static void pull(Key key, boolean down) {
        ServerPlayer player = key.player();
        Pull pull = PULLS.get(key);
        if (down == (pull != null && pull.down()) || down && !ready(key)) return;
        PULLS.put(key, down ? new Pull(player.getInventory().selected, 0, true)
                : new Pull(pull.slot(), pull.fired(), false));
        if (!key.use()) PacketDistributor.sendToPlayersTrackingEntity(player, new TriggerPayload(player.getId(), pulled(player)));
    }

    private static boolean pulled(ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values())
            if (PULLS.get(new Key(player, false, hand)) instanceof Pull pull && pull.down()) return true;
        return false;
    }

    public static boolean firing(ServerPlayer player) {
        return firing(new Key(player, false, InteractionHand.MAIN_HAND))
                || firing(new Key(player, false, InteractionHand.OFF_HAND));
    }

    public static boolean firing(Key key) {
        return PULLS.containsKey(key);
    }

    public static List<Key> firing() {
        return new ArrayList<>(PULLS.keySet());
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Key key : firing()) {
            ServerPlayer player = key.player();
            Pull pull = PULLS.get(key);
            if (player.hasDisconnected() || player.isRemoved() || !ready(key)
                    || key.hand() == InteractionHand.MAIN_HAND && player.getInventory().selected != pull.slot()) {
                pull(key, false);
                PULLS.remove(key);
            } else if (pull.down() && uses(key.stack())
                    && !(HeldBuilds.raised(player) != null && player.getUsedItemHand() == key.hand())) {
                pull(key, false);
            } else if (!pull.down() && pull.fired() >= TAP) {
                PULLS.remove(key);
            } else {
                PULLS.put(key, new Pull(pull.slot(), pull.fired() + 1, pull.down()));
            }
        }
    }

    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ServerPlayer target && event.getEntity() instanceof ServerPlayer viewer && pulled(target))
            PacketDistributor.sendToPlayer(viewer, new TriggerPayload(target.getId(), true));
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        PULLS.clear();
    }

    private Triggers() {}
}
