package com.misterblusky9.suityourself.mixin;

import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(LivingEntity.class)
abstract class PlayerLimbSprintMixin {
    @ModifyVariable(method = "setSprinting", at = @At("HEAD"), argsOnly = true)
    private boolean suityourself$restrictSprint(boolean sprint) {
        return sprint && !PlayerLimbPoses.get((LivingEntity) (Object) this).legs();
    }
}
