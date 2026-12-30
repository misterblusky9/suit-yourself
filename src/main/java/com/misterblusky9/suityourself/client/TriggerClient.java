package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.Triggers;
import com.misterblusky9.suityourself.network.TriggerPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public final class TriggerClient {
    private static final int SHOWN_TICKS = 2;
    private static final Map<Integer, Pull> PULLS = new HashMap<>();
    private static boolean down;
    private static boolean spent;
    private static int slot;

    private static final class Pull {
        private boolean down;
        private int shown;
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!event.isAttack() || minecraft.player == null || !Triggers.usable(minecraft.player)) return;
        if (shoots(minecraft.player)) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
        if (!down && !spent && ready(minecraft)) press(minecraft);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null) {
            PULLS.clear();
            down = false;
            spent = false;
            return;
        }
        boolean held = minecraft.options.keyAttack.isDown();
        if (down && (!held || !ready(minecraft)
                || Triggers.live(player, InteractionHand.MAIN_HAND) && player.getInventory().selected != slot)) release(player);
        if (!held) spent = false;
        else if (!down && !spent) {
            if (ready(minecraft)) press(minecraft);
            else spent = true;
        }
        expire(minecraft);
    }

    private static boolean shoots(LocalPlayer player) {
        ItemStack main = player.getMainHandItem();
        Handle handle = Handle.of(main);
        return main.isEmpty() || handle != null && handle.aimed();
    }

    private static boolean ready(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        return player != null && minecraft.screen == null && !FreeCursor.active() && !player.isHandsBusy()
                && Triggers.usable(player);
    }

    private static void press(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        down = true;
        spent = true;
        slot = player.getInventory().selected;
        if (shoots(player) && minecraft.gameMode != null) minecraft.gameMode.stopDestroyBlock();
        show(player.getId(), true);
        PacketDistributor.sendToServer(new TriggerPayload(player.getId(), true));
    }

    private static void release(LocalPlayer player) {
        down = false;
        show(player.getId(), false);
        PacketDistributor.sendToServer(new TriggerPayload(player.getId(), false));
    }

    public static void accept(TriggerPayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || payload.entity() == minecraft.player.getId()) return;
        show(payload.entity(), payload.down());
    }

    private static void show(int entity, boolean down) {
        if (!down && !PULLS.containsKey(entity)) return;
        Pull pull = PULLS.computeIfAbsent(entity, id -> new Pull());
        pull.down = down;
        if (down) pull.shown = SHOWN_TICKS;
    }

    private static void expire(Minecraft minecraft) {
        for (Iterator<Map.Entry<Integer, Pull>> pulls = PULLS.entrySet().iterator(); pulls.hasNext();) {
            Map.Entry<Integer, Pull> entry = pulls.next();
            Pull pull = entry.getValue();
            boolean over = !pull.down && pull.shown <= 0;
            if (pull.shown > 0) pull.shown--;
            if (over || minecraft.level.getEntity(entry.getKey()) == null) pulls.remove();
        }
    }

    public static boolean pressed(LivingEntity entity, HumanoidArm arm) {
        return PULLS.containsKey(entity.getId()) && Triggers.live(entity,
                arm == entity.getMainArm() ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND);
    }

    private TriggerClient() {}
}
