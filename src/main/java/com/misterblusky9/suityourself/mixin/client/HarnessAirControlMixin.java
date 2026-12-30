package com.misterblusky9.suityourself.mixin.client;

import com.misterblusky9.suityourself.client.PhysicsHarnessClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class HarnessAirControlMixin {
    @ModifyVariable(method = "handleRelativeFrictionAndCalculateMovement", at = @At("HEAD"), argsOnly = true)
    private Vec3 suityourself$noAirControl(Vec3 input) {
        return (Object) this instanceof LocalPlayer player ? input.scale(PhysicsHarnessClient.airControl(player)) : input;
    }
}
