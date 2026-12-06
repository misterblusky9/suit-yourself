package com.misterblusky9.suityourself.compat.photomancy.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.misterblusky9.suityourself.compat.photomancy.PhotomancyHats;
import dev.rew1nd.sableschematicapi.network.BlueprintToolServerActions;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = BlueprintToolServerActions.class, remap = false)
public abstract class BlueprintToolLookedHatMixin {
    @ModifyReturnValue(method = "lookedSubLevel", at = @At("RETURN"))
    private static ServerSubLevel suityourself$skipHats(ServerSubLevel target) {
        return target != null && PhotomancyHats.isHat(target) ? null : target;
    }
}
