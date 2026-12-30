package com.misterblusky9.suityourself.compat.create;

import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

public final class KeybindLinkClient {
    private static final int KEEPALIVE = 5;

    public static final KeyMapping TOGGLE = new KeyMapping("key.suityourself.toggle_keybind_links",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_ENTER, "key.categories.suityourself");

    private static Set<String> bound = Set.of();
    private static Set<String> consumed = Set.of();
    private static final Set<String> HELD = new HashSet<>();
    private static boolean changed;
    private static boolean active;
    private static boolean wanted = true;
    private static int cooldown;

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent event) -> event.register(TOGGLE));
        NeoForge.EVENT_BUS.addListener(KeybindLinkClient::onKey);
        NeoForge.EVENT_BUS.addListener(KeybindLinkClient::onMouse);
        NeoForge.EVENT_BUS.addListener(KeybindLinkClient::onTick);
    }

    static void open(KeybindLinkBlockEntity blockEntity, Player player) {
        if (player instanceof LocalPlayer)
            Minecraft.getInstance().setScreen(new KeybindLinkScreen(blockEntity.getBlockPos(), blockEntity.modifier(), blockEntity.key(), blockEntity.consume()));
    }

    static void bound(List<String> bindings, List<String> consuming) {
        bound = Set.copyOf(bindings);
        consumed = Set.copyOf(consuming);
        changed |= HELD.retainAll(bound);
        if (bound.isEmpty()) active = false;
    }

    private static void activate(boolean on) {
        active = on;
        if (!on && !HELD.isEmpty()) {
            HELD.clear();
            changed = false;
        }
        PacketDistributor.sendToServer(new KeybindLinkPayloads.Active(on));
    }

    private static boolean listening() {
        Minecraft minecraft = Minecraft.getInstance();
        return active && !bound.isEmpty() && minecraft.player != null && minecraft.screen == null && !minecraft.player.isSpectator();
    }

    private static void onKey(InputEvent.Key event) {
        if (!listening()) return;
        InputConstants.Key key = InputConstants.getKey(event.getKey(), event.getScanCode());
        if (event.getAction() == GLFW.GLFW_RELEASE) release(key);
        else if (event.getAction() == GLFW.GLFW_PRESS) press(key);
        if (consuming(key)) consume(key);
        flush();
    }

    private static void onMouse(InputEvent.MouseButton.Pre event) {
        if (!listening()) return;
        InputConstants.Key key = InputConstants.Type.MOUSE.getOrCreate(event.getButton());
        boolean swallow;
        if (event.getAction() == GLFW.GLFW_RELEASE) {
            swallow = consuming(key);
            release(key);
        } else {
            press(key);
            swallow = consuming(key);
        }
        if (swallow) event.setCanceled(true);
        flush();
    }

    private static boolean press(InputConstants.Key key) {
        boolean pressed = false;
        for (String binding : bound) {
            String[] parts = binding.split("\\|", 2);
            if (!parts[1].equals(key.getName())
                    || !KeyModifier.valueFromString(parts[0]).isActive(KeyConflictContext.IN_GAME)) continue;
            changed |= HELD.add(binding);
            pressed = true;
        }
        return pressed;
    }

    private static boolean release(InputConstants.Key key) {
        boolean released = HELD.removeIf(binding -> binding.endsWith("|" + key.getName()));
        changed |= released;
        return released;
    }

    private static boolean consuming(InputConstants.Key key) {
        for (String binding : HELD) if (consumed.contains(binding) && binding.endsWith("|" + key.getName())) return true;
        return false;
    }

    private static void consume(InputConstants.Key key) {
        for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            if (!mapping.getKey().equals(key)) continue;
            while (mapping.consumeClick()) {}
            mapping.setDown(false);
        }
    }

    private static void onTick(ClientTickEvent.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null) {
            bound = Set.of();
            consumed = Set.of();
            HELD.clear();
            changed = false;
            active = false;
            wanted = true;
            return;
        }
        while (TOGGLE.consumeClick()) wanted = !wanted;
        boolean want = wanted && !bound.isEmpty() && !minecraft.player.isSpectator();
        if (active != want) {
            if (bound.isEmpty()) active = false;
            else activate(want);
        }
        if (!listening() && !HELD.isEmpty()) {
            HELD.clear();
            changed = true;
        }
        changed |= HELD.removeIf(binding -> !KeyModifier.valueFromString(binding.split("\\|", 2)[0])
                .isActive(KeyConflictContext.IN_GAME));
        for (String binding : HELD) if (consumed.contains(binding)) consume(InputConstants.getKey(binding.split("\\|", 2)[1]));
        if (cooldown > 0) cooldown--;
        if (changed || !HELD.isEmpty() && cooldown == 0) flush();
    }

    private static void flush() {
        if (!changed && cooldown > 0) return;
        if (!changed && HELD.isEmpty()) return;
        PacketDistributor.sendToServer(new KeybindLinkPayloads.Held(List.copyOf(HELD)));
        changed = false;
        cooldown = KEEPALIVE;
    }

    private KeybindLinkClient() {}
}
