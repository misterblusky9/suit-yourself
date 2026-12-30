package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Aiming;
import com.misterblusky9.suityourself.build.Sight;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class ScopeView {
    private static final float EYE_RELIEF = 0.075F;
    private static final double AIMED_BOBBING = 0.25;
    private static final Matrix4f VIEW = new Matrix4f();

    public static void onHand(RenderHandEvent event) {
        VIEW.set(event.getPoseStack().last().pose());
    }

    static @Nullable Aiming aiming(HumanoidArm arm, float partialTick) {
        Aiming aiming = aiming(partialTick);
        return aiming == null || aiming.arm() != arm ? null : aiming;
    }

    private static @Nullable Aiming aiming(float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player == null || !minecraft.options.getCameraType().isFirstPerson()
                || minecraft.getCameraEntity() != minecraft.player ? null : Aiming.of(minecraft.player, partialTick);
    }

    static Vector3f toEye(PoseStack pose, Aiming aiming) {
        Vector3f sight = VIEW.invert(new Matrix4f()).mul(pose.last().pose())
                .transformPosition(new Vector3f((float) aiming.sight().x(), (float) aiming.sight().y(), (float) aiming.sight().z()));
        return new Vector3f(0.0F, 0.0F, -EYE_RELIEF).sub(sight).mul((float) aiming.amount());
    }

    static void shift(PoseStack pose, Vector3f by) {
        Matrix4f shifted = new Matrix4f(VIEW).translate(by).mul(VIEW.invert(new Matrix4f())).mul(pose.last().pose());
        pose.last().pose().set(shifted);
    }

    public static float bobbing(float partialTick) {
        Aiming aiming = aiming(partialTick);
        return aiming == null ? 1.0F : (float) Mth.lerp(aiming.amount(), 1.0, AIMED_BOBBING);
    }

    public static void onTurn(CalculatePlayerTurnEvent event) {
        Player player = Minecraft.getInstance().player;
        Sight sight = player == null || aiming(1.0F) == null ? null : Sight.of(player.getUseItem());
        if (sight == null || !sight.scoped()) return;
        double speed = (event.getCinematicCameraEnabled() ? 1.0 : 2.0) / Math.cbrt(sight.zoom());
        event.setMouseSensitivity(((event.getMouseSensitivity() * 0.6 + 0.2) * speed - 0.2) / 0.6);
    }

    private ScopeView() {}
}
