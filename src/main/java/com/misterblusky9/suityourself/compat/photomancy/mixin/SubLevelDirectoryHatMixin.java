package com.misterblusky9.suityourself.compat.photomancy.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.misterblusky9.suityourself.compat.photomancy.PhotomancyHats;
import dev.rew1nd.sableschematicapi.sublevel.SubLevelDirectoryService;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SubLevelDirectoryService.class, remap = false)
public abstract class SubLevelDirectoryHatMixin {
    @WrapOperation(
            method = "addLoadedRecords",
            at = @At(value = "INVOKE", target = "Ldev/ryanhcode/sable/sublevel/ServerSubLevel;isRemoved()Z"))
    private static boolean suityourself$skipLoadedHats(ServerSubLevel subLevel, Operation<Boolean> original) {
        return original.call(subLevel) || PhotomancyHats.isHat(subLevel);
    }
}
