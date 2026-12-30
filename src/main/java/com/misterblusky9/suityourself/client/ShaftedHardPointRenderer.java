package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.HatDummyBlock;
import com.misterblusky9.suityourself.build.ShaftedHardPointBlock;
import com.misterblusky9.suityourself.build.ShaftedHardPointBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.simibubi.create.content.kinetics.base.KineticBlockEntityRenderer;
import com.simibubi.create.foundation.blockEntity.renderer.SafeBlockEntityRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Quaternionf;

public final class ShaftedHardPointRenderer extends SafeBlockEntityRenderer<ShaftedHardPointBlockEntity> {
    @Override
    protected void renderSafe(ShaftedHardPointBlockEntity hardPoint, float partialTick, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay) {
        BlockState state = hardPoint.getBlockState();
        Direction.Axis axis = ShaftedHardPointBlock.front(state).getAxis();
        float angle = KineticBlockEntityRenderer.getAngleForBe(hardPoint, hardPoint.getBlockPos(), axis);
        pose.pushPose();
        pose.translate(0.5F, 0.5F, 0.5F);
        pose.mulPose(new Quaternionf().rotationAxis(angle,
                Direction.get(Direction.AxisDirection.POSITIVE, axis).step()));
        if (state.getValue(HatDummyBlock.UPRIGHT)) pose.mulPose(new Quaternionf(Bone.Facing.UP.turn()));
        HardPointModel.drawShaft(pose, buffers, light, overlay);
        pose.popPose();
    }
}
