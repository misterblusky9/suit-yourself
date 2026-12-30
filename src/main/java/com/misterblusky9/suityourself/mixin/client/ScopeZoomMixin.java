package com.misterblusky9.suityourself.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.build.Sight;
import net.minecraft.client.player.AbstractClientPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(AbstractClientPlayer.class)
public abstract class ScopeZoomMixin {
    @ModifyExpressionValue(method = "getFieldOfViewModifier", at = @At(value = "CONSTANT", args = "floatValue=0.1F"))
    private float suityourself$zoom(float modifier) {
        Sight sight = Sight.of(((AbstractClientPlayer) (Object) this).getUseItem());
        return sight == null || !sight.scoped() ? modifier : (float) (1.0 / sight.zoom());
    }
}
