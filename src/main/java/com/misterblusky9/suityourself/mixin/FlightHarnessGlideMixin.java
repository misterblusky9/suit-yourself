package com.misterblusky9.suityourself.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.item.FlightHarnessItem;
import com.misterblusky9.suityourself.item.PhysicsHarnessItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

@Mixin(LivingEntity.class)
abstract class FlightHarnessGlideMixin {
    @Unique
    private static boolean suityourself$harnessed(LivingEntity entity) {
        return FlightHarnessItem.worn(entity) || PhysicsHarnessItem.worn(entity);
    }

    @ModifyConstant(method = "travel", constant = @Constant(doubleValue = 0.75))
    private double suityourself$fullGravity(double original) {
        return suityourself$harnessed((LivingEntity) (Object) this) ? 0.0 : original;
    }

    @ModifyConstant(method = "travel", constant = @Constant(doubleValue = -0.1))
    private double suityourself$noDiveLift(double original) {
        return suityourself$harnessed((LivingEntity) (Object) this) ? 0.0 : original;
    }

    @ModifyConstant(method = "travel", constant = @Constant(doubleValue = 0.04))
    private double suityourself$noClimbLift(double original) {
        return suityourself$harnessed((LivingEntity) (Object) this) ? 0.0 : original;
    }

    @ModifyExpressionValue(method = "travel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 suityourself$bodyHeading(Vec3 look) {
        LivingEntity self = (LivingEntity) (Object) this;
        return PhysicsHarnessItem.worn(self) ? BodyPoses.heading(self, look) : look;
    }

    @WrapWithCondition(method = "travel",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;setSharedFlag(IZ)V"))
    private boolean suityourself$landOnClientGround(LivingEntity self, int flag, boolean value) {
        return !(self instanceof ServerPlayer player && suityourself$harnessed(player));
    }
}
