package com.misterblusky9.suityourself.compat.createbigcannons.mixin;

import com.misterblusky9.suityourself.build.HardPointPush;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import rbasamoyai.createbigcannons.compat.sable.SableCompat;
import rbasamoyai.createbigcannons.config.CBCConfigs;

@Mixin(value = SableCompat.class, remap = false)
public abstract class HeldRecoilMixin {
    @Inject(method = "recoilCannon", at = @At("HEAD"))
    private static void suityourself$kickHolder(Level level, Vec3 pos, Vec3 recoil, CallbackInfo ci) {
        if (!(Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel build)) return;
        double strength = CBCConfigs.server().compat.sableRecoilMultiplier.get();
        HardPointPush.kick(build, new Vector3d(recoil.x, recoil.y, recoil.z).mul(strength));
    }
}
