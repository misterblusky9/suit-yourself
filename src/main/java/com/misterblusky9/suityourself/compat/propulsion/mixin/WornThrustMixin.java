package com.misterblusky9.suityourself.compat.propulsion.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import com.misterblusky9.suityourself.build.HardPointPush;
import dev.propulsionteam.propulsionsimulated.content.thruster.SimulatedThrustAdapter;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(value = SimulatedThrustAdapter.class, remap = false)
abstract class WornThrustMixin {
    @ModifyVariable(method = "applyImpulseAtPoint(Ldev/ryanhcode/sable/sublevel/ServerSubLevel;Lorg/joml/Vector3d;Lorg/joml/Vector3d;)V",
            at = @At("HEAD"), argsOnly = true, ordinal = 1)
    private static Vector3d suityourself$wornThrust(Vector3d impulse, @Local(argsOnly = true) ServerSubLevel subLevel) {
        double factor = HardPointPush.thrustFactor(subLevel);
        return factor == 1.0D ? impulse : new Vector3d(impulse).mul(factor);
    }
}
