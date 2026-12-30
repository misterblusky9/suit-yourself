package com.misterblusky9.suityourself.compat.simulated.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagramView;
import com.misterblusky9.suityourself.compat.simulated.WornChain;
import com.misterblusky9.pym.api.client.RenderFrame;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.util.SimpleSubLevelGroupRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.joml.Matrix4f;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;

@Mixin(value = SimpleSubLevelGroupRenderer.class, remap = false)
public abstract class DiagramHardPointBodyMixin {
    @Inject(method = "renderGroup", at = @At("HEAD"), remap = false)
    private static void suityourself$drawOutOfSight(CallbackInfo ci) {
        RenderFrame.capture(null);
    }

    @WrapOperation(method = "renderGroup", at = @At(value = "INVOKE", target = "Ljava/util/Collection;isEmpty()Z"),
            remap = false)
    private static boolean suityourself$drawBodyAlone(Collection<?> subLevels, Operation<Boolean> original) {
        return !(subLevels instanceof WornChain) && original.call(subLevels);
    }

    @Inject(
            method = "renderGroup",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endBatch()V",
                    ordinal = 1
            ),
            remap = false
    )
    private static void suityourself$mannequinStandIn(CallbackInfo ci,
                                                      @Local(argsOnly = true) ClientLevel level,
                                                      @Local(argsOnly = true) Collection<ClientSubLevel> subLevels,
                                                      @Local(argsOnly = true, ordinal = 0) Matrix4f modelView,
                                                      @Local(argsOnly = true) Vector3d camera,
                                                      @Local(argsOnly = true) float partialTicks) {
        HardPointDiagramView.drawStandIn(level, subLevels, modelView, camera, partialTicks,
                Minecraft.getInstance().renderBuffers().bufferSource());
    }
}
