package com.misterblusky9.suityourself.compat.propulsion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.build.HardPointPush;
import dev.propulsionteam.propulsionsimulated.content.thruster.solid_fuel_thruster.SolidFuelThrusterBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SolidFuelThrusterBlockEntity.class, remap = false)
abstract class SolidFuelBurnRateMixin {
    @ModifyExpressionValue(method = "tickFuel", at = @At(value = "INVOKE",
            target = "Ldev/propulsionteam/propulsionsimulated/content/thruster/solid_fuel_thruster/SolidFuelThrusterBlockEntity;getEffectiveThrustPercentage()F"))
    private float suityourself$wornBurnRate(float throttle) {
        BlockEntity self = (BlockEntity) (Object) this;
        return (float) (throttle * HardPointPush.fuelFactor(self.getLevel(), self.getBlockPos()));
    }
}
