package com.misterblusky9.suityourself.compat.jade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.misterblusky9.suityourself.client.BuildAim;
import com.misterblusky9.suityourself.compat.jade.JadeHats;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import snownee.jade.overlay.RayTracing;

@Mixin(value = RayTracing.class, remap = false)
public abstract class JadeTargetMixin {
    @Shadow private @Nullable HitResult target;

    @WrapOperation(method = "rayTrace", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/phys/HitResult;getLocation()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 suityourself$lookWhereItShows(HitResult hit, Operation<Vec3> original) {
        return BuildAim.onBuild(hit) ? BuildAim.seen(hit) : original.call(hit);
    }

    @Inject(method = "fire", at = @At("RETURN"))
    private void suityourself$aimAtBuilds(CallbackInfo ci) {
        target = JadeHats.aimed(target);
    }
}
