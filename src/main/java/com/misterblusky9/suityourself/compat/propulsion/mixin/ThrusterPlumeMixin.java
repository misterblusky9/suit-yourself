package com.misterblusky9.suityourself.compat.propulsion.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.misterblusky9.suityourself.build.HardPointPush;
import com.misterblusky9.suityourself.build.JetBurns;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.propulsionteam.propulsionsimulated.content.thruster.ThrusterDamager;
import dev.propulsionteam.propulsionsimulated.utility.AbstractAreaDamagerBehaviour;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = ThrusterDamager.class, remap = false)
abstract class ThrusterPlumeMixin {
    @ModifyVariable(method = "calculateDamageZone", at = @At("STORE"), name = "potentialPlumeLength")
    private double suityourself$plumeLength(double length) {
        return length * suityourself$scale();
    }

    @ModifyVariable(method = "calculateDamageZone", at = @At("STORE"), name = "crossSection")
    private double suityourself$plumeWidth(double width) {
        return width * suityourself$scale();
    }

    @ModifyVariable(method = "calculateDamageZone", at = @At("STORE"), name = "plumeStartOffset")
    private double suityourself$plumeGap(double gap) {
        return gap * suityourself$scale();
    }

    @ModifyExpressionValue(method = "applyDamage", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/Vec3;distanceToSqr(Lnet/minecraft/world/phys/Vec3;)D"))
    private double suityourself$jetDistance(double distanceSqr) {
        double scale = suityourself$scale();
        return distanceSqr / (scale * scale);
    }

    @WrapMethod(method = "applyDamage")
    private void suityourself$onlyExposedParts(LivingEntity entity, DamageSource source,
                                               AbstractAreaDamagerBehaviour.DamageZone zone, Operation<Void> original) {
        AbstractAreaDamagerBehaviour.WorldOrientedBox box = zone.worldBox();
        if (entity instanceof Player player && box != null
                && !JetBurns.burns(player, box.center(), box.direction(), zone.dimensions())) return;
        original.call(entity, source, zone);
    }

    private double suityourself$scale() {
        BlockEntity owner = ((BlockEntityBehaviour) (Object) this).blockEntity;
        return HardPointPush.scaleAt(owner.getLevel(), owner.getBlockPos());
    }
}
