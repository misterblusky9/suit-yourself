package com.misterblusky9.suityourself.mixin.client;

import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.build.SuitDynamics;
import com.misterblusky9.suityourself.build.BodyPoses;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(HumanoidModel.class)
abstract class HarnessHeadMixin {
    @Unique
    private static float suityourself$freedom(LivingEntity entity) {
        return BodyPoses.headFreedom(entity, Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true));
    }

    @ModifyExpressionValue(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getFallFlyingTicks()I"))
    private int suityourself$noVanillaGlideLimbs(int ticks, @Local(argsOnly = true) LivingEntity entity) {
        return SuitDynamics.active(entity) ? 0 : ticks;
    }

    @ModifyVariable(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"),
            argsOnly = true, ordinal = 3)
    private float suityourself$headYaw(float yaw, @Local(argsOnly = true) LivingEntity entity) {
        return yaw * suityourself$freedom(entity);
    }

    @ModifyVariable(method = "setupAnim(Lnet/minecraft/world/entity/LivingEntity;FFFFF)V", at = @At("HEAD"),
            argsOnly = true, ordinal = 4)
    private float suityourself$headPitch(float pitch, @Local(argsOnly = true) LivingEntity entity) {
        return pitch * suityourself$freedom(entity);
    }
}
