package com.misterblusky9.suityourself.compat.create.mixin;

import com.misterblusky9.suityourself.compat.create.HatContraptions;
import com.simibubi.create.content.contraptions.piston.MechanicalPistonBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = MechanicalPistonBlockEntity.class, remap = false)
public abstract class PistonRestoreMixin {
    @ModifyVariable(method = "assemble", at = @At("STORE"), ordinal = 0)
    private float suityourself$restoreAtTheEnd(float offset) {
        return HatContraptions.restoring() ? 0.5F : offset;
    }
}
