package com.misterblusky9.suityourself.mixin.client;

import com.misterblusky9.suityourself.build.PlayerPostures;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
abstract class PlayerPostureSwimMixin {
    @Inject(method = "getSwimAmount", at = @At("HEAD"), cancellable = true)
    private void suityourself$heldSwimBlend(float partialTick, CallbackInfoReturnable<Float> cir) {
        var hold = PlayerPostures.effective((LivingEntity) (Object) this);
        if (hold != null) cir.setReturnValue(hold.pose() == Pose.SWIMMING ? 1.0F : 0.0F);
    }
}
