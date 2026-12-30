package com.misterblusky9.suityourself.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.misterblusky9.suityourself.client.ScopeView;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(GameRenderer.class)
public abstract class ScopeBobMixin {
    @ModifyExpressionValue(method = "bobView", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/Mth;lerp(FFF)F"))
    private float suityourself$steady(float bob, @Local(argsOnly = true) float partialTick) {
        return bob * ScopeView.bobbing(partialTick);
    }
}
