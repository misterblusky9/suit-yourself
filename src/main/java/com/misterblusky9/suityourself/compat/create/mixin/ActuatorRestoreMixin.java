package com.misterblusky9.suityourself.compat.create.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.compat.create.HatContraptions;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = {MechanicalPistonBlockEntity.class, PulleyBlockEntity.class}, remap = false)
public abstract class ActuatorRestoreMixin {
    @ModifyExpressionValue(method = "assemble", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/content/contraptions/ContraptionCollider;isCollidingWithWorld(Lnet/minecraft/world/level/Level;Lcom/simibubi/create/content/contraptions/TranslatingContraption;Lnet/minecraft/core/BlockPos;Lnet/minecraft/core/Direction;)Z"))
    private boolean suityourself$restoreInPlace(boolean colliding) {
        return colliding && !HatContraptions.restoring();
    }
}
