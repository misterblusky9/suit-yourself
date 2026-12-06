package com.misterblusky9.suityourself.compat.photomancy.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.misterblusky9.suityourself.compat.photomancy.PhotomancyHats;
import dev.ryanhcode.sable.sublevel.SubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(targets = "dev.rew1nd.sableschematicapi.survival.camera.client.CameraViewfinderCandidates", remap = false)
public abstract class CameraViewfinderHatMixin {
    @WrapOperation(
            method = "find",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/SubLevel;isRemoved()Z"))
    private static boolean suityourself$skipHats(SubLevel body, Operation<Boolean> original) {
        return original.call(body) || PhotomancyHats.isHat(body);
    }
}
