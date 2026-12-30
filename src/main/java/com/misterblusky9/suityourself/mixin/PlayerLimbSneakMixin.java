package com.misterblusky9.suityourself.mixin;

import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
abstract class PlayerLimbSneakMixin {
    @ModifyVariable(method = "setShiftKeyDown", at = @At("HEAD"), argsOnly = true)
    private boolean suityourself$restrictSneak(boolean sneak) {
        return sneak && !((Object) this instanceof Player player && PlayerLimbPoses.get(player).legs());
    }
}
