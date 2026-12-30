package com.misterblusky9.suityourself.mixin.client;

import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.build.PlayerPostures;
import net.minecraft.world.entity.Pose;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
abstract class BodyPoseRenderMixin {
    @Inject(method = "setupRotations(Lnet/minecraft/client/player/AbstractClientPlayer;Lcom/mojang/blaze3d/vertex/PoseStack;FFFF)V",
            at = @At("HEAD"), cancellable = true)
    private void suityourself$bodyPose(AbstractClientPlayer player, PoseStack poseStack, float bob, float yBodyRot,
                                       float partialTick, float scale, CallbackInfo ci) {
        Quaterniond pose = BodyPoses.get(player, partialTick);
        if (pose == null) {
            var hold = PlayerPostures.effective(player);
            if (hold == null || hold.pose() != Pose.SWIMMING) return;
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F - yBodyRot));
            poseStack.mulPose(Axis.XP.rotationDegrees(hold.pitch()));
            poseStack.translate(0.0F, -1.0F, 0.3F);
            ci.cancel();
            return;
        }
        float pivot = (float) BodyPoses.PIVOT;
        poseStack.translate(0.0F, pivot, 0.0F);
        poseStack.mulPose(new Quaternionf(pose).mul(Axis.YP.rotation((float) Math.PI)));
        poseStack.translate(0.0F, -pivot, 0.0F);
        ci.cancel();
    }
}
