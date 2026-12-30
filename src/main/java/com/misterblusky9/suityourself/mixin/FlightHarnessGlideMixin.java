package com.misterblusky9.suityourself.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.misterblusky9.suityourself.build.SuitDynamics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
abstract class FlightHarnessGlideMixin {
    @Unique
    private int suityourself$airTicks;
    @Unique
    private double suityourself$entrySpeed;

    @Unique
    private boolean suityourself$aloft() {
        return suityourself$airTicks > SuitDynamics.JUMP_TICKS && (Object) this instanceof Player player
                && !player.onGround() && SuitDynamics.active(player) && SuitDynamics.eligible(player);
    }

    @Unique
    private boolean suityourself$harnessGlide() {
        return (Object) this instanceof Player player && (player.isFallFlying()
                || com.misterblusky9.suityourself.build.SuitFlightState.flight(player))
                && SuitDynamics.active(player) && SuitDynamics.eligible(player);
    }

    @Inject(method = "travel", at = @At("HEAD"))
    private void suityourself$beforeTravel(Vec3 input, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        boolean free = self instanceof Player player && !player.onGround() && SuitDynamics.eligible(player);
        suityourself$airTicks = free ? suityourself$airTicks + 1 : 0;
        suityourself$entrySpeed = self.getDeltaMovement().horizontalDistance();
        if (self.isFallFlying() && suityourself$harnessGlide()) self.checkSlowFallDistance();
    }

    @Inject(method = "travel", at = @At("TAIL"))
    private void suityourself$flyIntoWall(Vec3 input, CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;
        if (self.level().isClientSide || !self.horizontalCollision || !suityourself$harnessGlide()) return;
        int damage = (int) ((suityourself$entrySpeed - self.getDeltaMovement().horizontalDistance()) * 10.0 - 3.0);
        if (damage <= 0) return;
        var sounds = self.getFallSounds();
        self.playSound(damage > 4 ? sounds.big() : sounds.small(), 1.0F, 1.0F);
        self.hurt(self.damageSources().flyIntoWall(), damage);
    }

    @ModifyExpressionValue(method = "travel", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;isFallFlying()Z"))
    private boolean suityourself$continuousTravel(boolean original) {
        return original && !SuitDynamics.active((LivingEntity) (Object) this);
    }

    @ModifyConstant(method = "travel", constant = @Constant(floatValue = 0.91F))
    private float suityourself$airRetention(float original) {
        return suityourself$aloft() ? 0.99F : original;
    }

    @WrapOperation(method = "handleRelativeFrictionAndCalculateMovement", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;moveRelative(FLnet/minecraft/world/phys/Vec3;)V"))
    private void suityourself$steerOnly(LivingEntity self, float speed, Vec3 input, Operation<Void> original) {
        Vec3 before = self.getDeltaMovement();
        original.call(self, speed, input);
        if (suityourself$aloft()) {
            self.setDeltaMovement(SuitDynamics.limitAirInput(before, self.getDeltaMovement(), speed / 0.09));
        }
    }
}
