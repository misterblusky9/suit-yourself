package com.misterblusky9.suityourself.compat.propulsion.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.misterblusky9.suityourself.build.HardPointPush;
import dev.propulsionteam.propulsionsimulated.content.thruster.thruster.ThrusterBlockEntity;
import dev.propulsionteam.propulsionsimulated.content.thruster.vector_thruster.liquid_vector_thruster.LiquidVectorThrusterBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {ThrusterBlockEntity.class, LiquidVectorThrusterBlockEntity.class}, remap = false)
abstract class ThrusterFuelRateMixin {
    @ModifyReturnValue(method = "getFuelConsumptionPerTickAtFullThrottle", at = @At("RETURN"))
    private double suityourself$wornFuelRate(double rate) {
        BlockEntity self = (BlockEntity) (Object) this;
        return rate * HardPointPush.fuelFactor(self.getLevel(), self.getBlockPos());
    }
}
