package com.misterblusky9.suityourself.mixin.client;

import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.build.PlayerPostures;
import net.minecraft.world.entity.Pose;
import com.misterblusky9.suityourself.client.HandleRendering;
import com.misterblusky9.suityourself.client.PlayerLimbPoseClient;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HumanoidModel.class)
abstract class PlayerLimbAnimationMixin {
    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"))
    private void suityourself$heldCrouch(LivingEntity entity, float swing, float amount, float age,
                                         float yaw, float pitch, CallbackInfo ci) {
        var hold = PlayerPostures.effective(entity);
        if (hold != null) ((HumanoidModel<?>) (Object) this).crouching = hold.pose() == Pose.CROUCHING;
    }

    @Inject(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("TAIL"))
    private void suityourself$driveLimbs(LivingEntity entity, float swing, float amount, float age,
                                         float yaw, float pitch, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        HandleRendering.aimArms(entity, model, age);
        PlayerLimbPoseClient.apply(entity, model.rightArm, PlayerLimbPoses.RIGHT_ARM, true);
        PlayerLimbPoseClient.apply(entity, model.leftArm, PlayerLimbPoses.LEFT_ARM, false);
        PlayerLimbPoseClient.apply(entity, model.rightLeg, PlayerLimbPoses.RIGHT_LEG, true);
        PlayerLimbPoseClient.apply(entity, model.leftLeg, PlayerLimbPoses.LEFT_LEG, false);
    }
}
