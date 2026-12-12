package com.misterblusky9.suityourself.compat.propulsion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.build.HardPointPush;
import dev.propulsionteam.propulsionsimulated.content.thruster.ion_thruster.IonThrusterBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Slice;

@Mixin(value = IonThrusterBlockEntity.class, remap = false)
abstract class IonThrusterEnergyRateMixin {
    @ModifyExpressionValue(method = {"updateThrust", "updateMultiblockIonThrust"},
            at = @At(value = "INVOKE", target = "Lnet/neoforged/neoforge/common/ModConfigSpec$DoubleValue;get()Ljava/lang/Object;",
                    ordinal = 0),
            slice = @Slice(from = @At(value = "FIELD",
                    target = "Ldev/propulsionteam/propulsionsimulated/PropulsionConfig;ION_THRUSTER_FE_PER_TICK_AT_FULL_THROTTLE:Lnet/neoforged/neoforge/common/ModConfigSpec$DoubleValue;")))
    private Object suityourself$wornEnergyRate(Object rate) {
        BlockEntity self = (BlockEntity) (Object) this;
        return (Double) rate * HardPointPush.fuelFactor(self.getLevel(), self.getBlockPos());
    }
}
