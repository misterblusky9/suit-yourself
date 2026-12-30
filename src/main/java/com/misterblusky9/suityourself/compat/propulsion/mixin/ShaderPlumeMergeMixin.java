package com.misterblusky9.suityourself.compat.propulsion.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.misterblusky9.suityourself.compat.propulsion.ShaderPlumeGroups;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.propulsionteam.propulsionsimulated.client.render.plume.PlumeRenderParams;
import dev.propulsionteam.propulsionsimulated.client.render.plume.ThrusterVisualEffects;
import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = ThrusterVisualEffects.class, remap = false)
abstract class ShaderPlumeMergeMixin {
    @WrapOperation(method = "renderInternal", at = @At(value = "INVOKE", target =
            "Ldev/propulsionteam/propulsionsimulated/client/render/plume/PlumeRenderer;render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;Ldev/propulsionteam/propulsionsimulated/client/render/plume/PlumeRenderParams;FLnet/minecraft/world/phys/Vec3;Lorg/joml/Quaternionf;)V"),
            remap = false, require = 0)
    private static void suityourself$merge(PoseStack pose, MultiBufferSource buffers,
                                           PlumeRenderParams params, float time, Vec3 exhaust,
                                           Quaternionf orientation, Operation<Void> original,
                                           @Local(argsOnly = true) AbstractThrusterBlockEntity engine,
                                           @Local(argsOnly = true, ordinal = 0) float partialTicks) {
        var group = ShaderPlumeGroups.find(engine, partialTicks, exhaust);
        if (group == null) {
            original.call(pose, buffers, params, time, exhaust, orientation);
            return;
        }
        if (!group.leader()) return;

        float radius = (float) Math.max(params.radius() * Math.sqrt(group.count()),
                group.spread() + params.radius());
        float cap = (float) Math.min(radius, Math.max(params.capRadius() * Math.sqrt(group.count()),
                group.spread() + params.capRadius()));
        var merged = new PlumeRenderParams(params.direction(), params.power(), params.length(), radius,
                params.alpha(), params.red(), params.green(), params.blue(), params.shape(),
                params.dyeColor(), cap, params.flare(), params.settle());
        pose.pushPose();
        try {
            Vec3 offset = group.offset();
            pose.translate(offset.x, offset.y, offset.z);
            original.call(pose, buffers, merged, time, exhaust, orientation);
        } finally {
            pose.popPose();
        }
    }
}
