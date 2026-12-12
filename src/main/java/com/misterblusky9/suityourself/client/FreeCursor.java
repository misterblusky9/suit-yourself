package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Vector3d;
import org.joml.Vector4d;
import org.lwjgl.glfw.GLFW;

public final class FreeCursor {
    public static final KeyMapping UNLOCK_MOUSE = new KeyMapping("key.suityourself.unlock_mouse",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT,"key.categories.suityourself");

    private static boolean active;

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(UNLOCK_MOUSE);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        boolean wanted = UNLOCK_MOUSE.isDown() && eligible(minecraft);
        if (wanted) {
            active = true;
            if (minecraft.mouseHandler.isMouseGrabbed()) minecraft.mouseHandler.releaseMouse();
        } else if (active) {
            active = false;
            if (minecraft.screen == null) minecraft.mouseHandler.grabMouse();
        }
    }

    public static void onMouseButton(InputEvent.MouseButton.Pre event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!active || event.getAction() != GLFW.GLFW_PRESS || minecraft.screen != null
                || minecraft.getOverlay() != null) return;
        event.setCanceled(true);
        if (event.getButton() == GLFW.GLFW_MOUSE_BUTTON_RIGHT && eligible(minecraft)) use(minecraft);
    }

    private static boolean eligible(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        return player != null && minecraft.level != null && minecraft.gameMode != null && minecraft.screen == null
                && minecraft.getOverlay() == null && !player.isSpectator()
                && minecraft.options.getCameraType().isFirstPerson() && minecraft.getCameraEntity() == player
                && HatRendering.worn(player) != null
                && HatStandBlockEntity.firstPersonRendered(HatRendering.headwear(player));
    }

    private static void use(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.gameMode == null || player.isHandsBusy()) return;
        BlockHitResult hit = pick(minecraft);
        if (hit == null) return;
        for (InteractionHand hand : InteractionHand.values()) {
            InteractionResult result = minecraft.gameMode.useItemOn(player, hand, hit);
            if (result.consumesAction()) {
                if (result.shouldSwing()) player.swing(hand);
                return;
            }
            if (result == InteractionResult.FAIL) return;
        }
    }

    private static @Nullable BlockHitResult pick(Minecraft minecraft) {
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) return null;
        Window window = minecraft.getWindow();
        if (window.getScreenWidth() <= 0 || window.getScreenHeight() <= 0) return null;
        double x = minecraft.mouseHandler.xpos() / window.getScreenWidth() * 2.0D - 1.0D;
        double y = 1.0D - minecraft.mouseHandler.ypos() / window.getScreenHeight() * 2.0D;
        CollisionContext context = CollisionContext.of(player);
        BlockHitResult best = null;
        double bestDepth = Double.POSITIVE_INFINITY;
        for (HatFirstPersonRenderer.Drawn drawn : HatFirstPersonRenderer.drawn()) {
            if (drawn.mirror().isRemoved()) continue;
            BoundingBox3ic bounds = drawn.mirror().getPlot().getBoundingBox();
            if (bounds == null) continue;
            Matrix4d unproject = new Matrix4d(drawn.clip()).invert();
            Vec3 from = plot(unproject.transformProject(x, y, -1.0D, new Vector3d()), drawn);
            Vec3 to = plot(unproject.transformProject(x, y, 1.0D, new Vector3d()), drawn);
            AABB box = new AABB(bounds.minX(), bounds.minY(), bounds.minZ(),
                    bounds.maxX() + 1.0D, bounds.maxY() + 1.0D, bounds.maxZ() + 1.0D);
            Vec3 entry = box.contains(from) ? from : box.clip(from, to).orElse(null);
            if (entry == null) continue;
            Vec3 exit = box.contains(to) ? to : box.clip(to, from).orElse(to);
            BlockHitResult hit = BlockGetter.traverseBlocks(entry, exit, level,
                    (getter, pos) -> clip(getter, pos, entry, exit, context), getter -> null);
            if (hit == null) continue;
            double depth = depth(drawn, hit.getLocation());
            if (depth >= bestDepth) continue;
            bestDepth = depth;
            best = hit;
        }
        return best;
    }

    private static @Nullable BlockHitResult clip(ClientLevel level, BlockPos pos, Vec3 from, Vec3 to,
                                                 CollisionContext context) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.is(ModBlocks.HAT_DUMMY.get())) return null;
        return level.clipWithInteractionOverride(from, to, pos, state.getShape(level, pos, context), state);
    }

    private static Vec3 plot(Vector3d local, HatFirstPersonRenderer.Drawn drawn) {
        return new Vec3(local.x + drawn.origin().x(), local.y + drawn.origin().y(), local.z + drawn.origin().z());
    }

    private static double depth(HatFirstPersonRenderer.Drawn drawn, Vec3 location) {
        Vector4d clip = drawn.clip().transform(new Vector4d(location.x - drawn.origin().x(),
                location.y - drawn.origin().y(), location.z - drawn.origin().z(), 1.0D));
        return clip.z / clip.w;
    }

    private FreeCursor() {}
}
