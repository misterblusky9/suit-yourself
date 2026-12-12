package com.misterblusky9.suityourself.compat.propulsion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.build.HardPointPush;
import dev.propulsionteam.propulsionsimulated.content.thruster.rcs_thruster.RcsThrusterBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RcsThrusterBlockEntity.class, remap = false)
abstract class RcsHydrazineDrainMixin {
    @ModifyExpressionValue(method = "tick", at = @At(value = "INVOKE",
            target = "Ldev/propulsionteam/propulsionsimulated/content/thruster/rcs_thruster/RcsThrusterBlockEntity;currentThrust()D"))
    private double suityourself$wornHydrazineDrain(double thrust) {
        BlockEntity self = (BlockEntity) (Object) this;
        return thrust * HardPointPush.fuelFactor(self.getLevel(), self.getBlockPos());
    }
}
