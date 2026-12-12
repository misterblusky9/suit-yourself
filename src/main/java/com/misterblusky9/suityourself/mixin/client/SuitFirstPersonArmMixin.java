package com.misterblusky9.suityourself.mixin.client;

import com.misterblusky9.suityourself.client.SuitFirstPersonArm;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(PlayerRenderer.class)
public abstract class SuitFirstPersonArmMixin {
    @Inject(method = "renderHand", at = @At("TAIL"))
    private void suityourself$drawArmBuilds(PoseStack pose, MultiBufferSource buffers, int light,
                                            AbstractClientPlayer player, ModelPart arm, ModelPart sleeve,
                                            CallbackInfo ci) {
        SuitFirstPersonArm.draw((PlayerRenderer) (Object) this, pose, buffers, light, player, arm);
    }
}
