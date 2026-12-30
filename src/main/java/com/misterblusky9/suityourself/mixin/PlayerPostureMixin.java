package com.misterblusky9.suityourself.mixin;

import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.build.PlayerPostures;
import com.misterblusky9.suityourself.build.SuitDynamics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Entity.class)
abstract class PlayerPostureMixin {
    @ModifyVariable(method = "setPose", at = @At("HEAD"), argsOnly = true)
    private Pose suityourself$resolvePose(Pose requested) {
        if (!((Object) this instanceof Player player)) return requested;
        PlayerPostures.requested(player, requested);
        var hold = PlayerLimbPoses.get(player).posture();
        if (hold == null || !PlayerPostures.eligible(player) || (!PlayerPostures.locomotor(requested)
                && !(requested == Pose.FALL_FLYING && SuitDynamics.active(player)))) return requested;
        if (!((PlayerPostureAccess) player).suityourself$canFit(hold.pose())) return requested;
        return hold.pose();
    }
}
