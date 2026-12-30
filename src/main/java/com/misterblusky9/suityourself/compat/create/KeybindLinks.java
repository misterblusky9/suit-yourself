package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.item.ModCreativeTabs;
import com.misterblusky9.suityourself.network.ModNetwork;
import com.simibubi.create.AllSoundEvents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.regex.Pattern;

public final class KeybindLinks {
    public static final String NO_MODIFIER = "NONE";
    public static final String UNBOUND = "key.keyboard.unknown";
    static final int MAX_NAME = 64;
    static final int MAX_KEYS = 64;
    private static final int TIMEOUT = 30;
    private static final int TAP = 4;
    private static final Set<String> MODIFIERS = Set.of(NO_MODIFIER, "SHIFT", "CONTROL", "ALT");
    private static final Pattern KEY = Pattern.compile("key\\.(keyboard|mouse)\\.[a-z0-9._-]+");

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(SuitYourself.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SuitYourself.MOD_ID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, SuitYourself.MOD_ID);

    public static final DeferredBlock<KeybindLinkBlock> BLOCK = BLOCKS.register("keybind_link",
            () -> new KeybindLinkBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.STRIPPED_SPRUCE_WOOD)
                    .mapColor(MapColor.TERRACOTTA_BROWN).forceSolidOn()));

    public static final DeferredItem<BlockItem> ITEM = ITEMS.register("keybind_link",
            () -> new BlockItem(BLOCK.get(), new Item.Properties()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<KeybindLinkBlockEntity>> BLOCK_ENTITY =
            BLOCK_ENTITIES.register("keybind_link", () -> BlockEntityType.Builder.<KeybindLinkBlockEntity>of(
                    (pos, state) -> new KeybindLinkBlockEntity(KeybindLinks.BLOCK_ENTITY.get(), pos, state),
                    BLOCK.get()).build(null));

    private static final Map<ServerPlayer, Set<String>> CLAIMED = new WeakHashMap<>();
    private static final Map<ServerPlayer, Set<String>> CONSUMED = new WeakHashMap<>();
    private static final Map<ServerPlayer, Set<String>> SENT = new WeakHashMap<>();
    private static final Map<ServerPlayer, Set<String>> SENT_CONSUMED = new WeakHashMap<>();
    private static final Map<ServerPlayer, Held> HELD = new WeakHashMap<>();
    private static final Set<ServerPlayer> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ServerPlayer> CLAIMED_WORN = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ServerPlayer> WEARING = Collections.newSetFromMap(new WeakHashMap<>());
    private static final Set<ServerPlayer> ANNOUNCED = Collections.newSetFromMap(new WeakHashMap<>());

    private record Held(Set<String> bindings, Map<String, Integer> pressed, int at) {}

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        modBus.addListener(KeybindLinks::addToTab);
        NeoForge.EVENT_BUS.addListener(KeybindLinks::onServerTick);
        ModNetwork.extra(registrar -> {
            registrar.playToServer(KeybindLinkPayloads.Bind.TYPE, KeybindLinkPayloads.Bind.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer player) payload.handle(player);
                    }));
            registrar.playToServer(KeybindLinkPayloads.Held.TYPE, KeybindLinkPayloads.Held.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer player) held(player, payload.bindings());
                    }));
            registrar.playToServer(KeybindLinkPayloads.Active.TYPE, KeybindLinkPayloads.Active.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> {
                        if (context.player() instanceof ServerPlayer player) active(player, payload.on());
                    }));
            registrar.playToClient(KeybindLinkPayloads.Bound.TYPE, KeybindLinkPayloads.Bound.STREAM_CODEC,
                    (payload, context) -> context.enqueueWork(() -> KeybindLinkClient.bound(payload.bindings(), payload.consumed())));
        });
    }

    public static @Nullable String binding(String modifier, String key) {
        if (!validModifier(modifier) || !KEY.matcher(key).matches() || UNBOUND.equals(key)) return null;
        return modifier + "|" + key;
    }

    static boolean validModifier(String modifier) {
        return MODIFIERS.contains(modifier);
    }

    static void claim(ServerPlayer player, String binding, boolean consume, boolean worn) {
        if (worn) CLAIMED_WORN.add(player);
        CLAIMED.computeIfAbsent(player, p -> new HashSet<>()).add(binding);
        if (consume) CONSUMED.computeIfAbsent(player, p -> new HashSet<>()).add(binding);
    }

    static void active(ServerPlayer player, boolean on) {
        if (on == ACTIVE.contains(player)) return;
        if (!on) {
            stop(player);
            return;
        }
        if (SENT.getOrDefault(player, Set.of()).isEmpty() || player.isSpectator()) return;
        ACTIVE.add(player);
        HELD.remove(player);
        announce(player);
    }

    private static void stop(ServerPlayer player) {
        if (!ACTIVE.remove(player)) return;
        HELD.remove(player);
        announce(player);
    }

    private static void announce(ServerPlayer player) {
        boolean on = ACTIVE.contains(player) && WEARING.contains(player);
        if (on == ANNOUNCED.contains(player)) return;
        if (on) ANNOUNCED.add(player);
        else ANNOUNCED.remove(player);
        sound(player, (on ? AllSoundEvents.CONTROLLER_PUT : AllSoundEvents.CONTROLLER_TAKE).getMainEvent());
        player.displayClientMessage(Component.translatable("suityourself.keybind_link." + (on ? "start" : "stop") + "_controlling",
                BLOCK.get().getName().getString()), true);
    }

    private static void sound(ServerPlayer player, SoundEvent sound) {
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.BLOCKS,
                1.0F, 0.95F + 0.1F * player.getRandom().nextFloat());
    }

    static boolean held(ServerPlayer player, String binding) {
        if (!ACTIVE.contains(player)) return false;
        Held held = HELD.get(player);
        if (held == null) return false;
        int now = player.server.getTickCount();
        if (now - held.pressed().getOrDefault(binding, Integer.MIN_VALUE / 2) <= TAP) return true;
        return now - held.at() <= TIMEOUT && held.bindings().contains(binding);
    }

    private static void held(ServerPlayer player, List<String> bindings) {
        if (!ACTIVE.contains(player)) return;
        Set<String> bound = SENT.getOrDefault(player, Set.of());
        Held last = HELD.get(player);
        int now = player.server.getTickCount();
        Set<String> held = new HashSet<>();
        Map<String, Integer> pressed = new HashMap<>(last == null ? Map.of() : last.pressed());
        pressed.values().removeIf(at -> now - at > TAP);
        for (String binding : bindings) {
            if (!bound.contains(binding)) continue;
            held.add(binding);
            if (last == null || !last.bindings().contains(binding)) pressed.put(binding, now);
        }
        HELD.put(player, new Held(held, pressed, now));
    }

    private static void onServerTick(ServerTickEvent.Post event) {
        Set<ServerPlayer> players = new HashSet<>(CLAIMED.keySet());
        players.addAll(SENT.keySet());
        for (ServerPlayer player : players) {
            Set<String> now = CLAIMED.getOrDefault(player, Set.of());
            Set<String> consumed = CONSUMED.getOrDefault(player, Set.of());
            if (player.hasDisconnected()) {
                SENT.remove(player);
                SENT_CONSUMED.remove(player);
                HELD.remove(player);
                ACTIVE.remove(player);
                WEARING.remove(player);
                ANNOUNCED.remove(player);
                continue;
            }
            if (CLAIMED_WORN.contains(player)) WEARING.add(player);
            else WEARING.remove(player);
            announce(player);
            if (now.equals(SENT.getOrDefault(player, Set.of()))
                    && consumed.equals(SENT_CONSUMED.getOrDefault(player, Set.of()))) continue;
            PacketDistributor.sendToPlayer(player, new KeybindLinkPayloads.Bound(List.copyOf(now), List.copyOf(consumed)));
            if (now.isEmpty()) {
                SENT.remove(player);
                SENT_CONSUMED.remove(player);
                stop(player);
            } else {
                SENT.put(player, Set.copyOf(now));
                SENT_CONSUMED.put(player, Set.copyOf(consumed));
            }
        }
        CLAIMED.clear();
        CLAIMED_WORN.clear();
        CONSUMED.clear();
    }

    private static void addToTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == ModCreativeTabs.MAIN.getKey()) event.accept(ITEM.get());
    }

    private KeybindLinks() {}
}
