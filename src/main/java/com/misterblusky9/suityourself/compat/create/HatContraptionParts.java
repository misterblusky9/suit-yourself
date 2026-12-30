package com.misterblusky9.suityourself.compat.create;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import com.simibubi.create.content.contraptions.Contraption;
import com.simibubi.create.content.contraptions.render.ClientContraption;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.BitSet;
import java.util.List;

public final class HatContraptionParts {
    private static boolean drawing;

    public static boolean drawing() {
        return drawing && RenderSystem.isOnRenderThread();
    }

    public static void draw(Contraption contraption, PoseStack pose, MultiBufferSource buffers, int light,
                            float partialTick) {
        ClientContraption client = contraption.getOrCreateClientContraptionLazy();
        List<BlockEntity> blockEntities = client.renderedBlockEntityView;
        BitSet shown = client.getAndAdjustShouldRenderBlockEntities();
        drawing = true;
        try {
            for (int i = shown.nextSetBit(0); i >= 0 && i < blockEntities.size(); i = shown.nextSetBit(i + 1)) {
                BlockEntity blockEntity = blockEntities.get(i);
                BlockEntityRenderer<BlockEntity> renderer =
                        Minecraft.getInstance().getBlockEntityRenderDispatcher().getRenderer(blockEntity);
                if (renderer == null) continue;
                BlockPos pos = blockEntity.getBlockPos();
                PoseStack at = new PoseStack();
                at.last().pose().set(pose.last().pose());
                at.last().normal().set(pose.last().normal());
                at.translate(pos.getX(), pos.getY(), pos.getZ());
                try {
                    renderer.render(blockEntity, partialTick, at, buffers, light, OverlayTexture.NO_OVERLAY);
                } catch (RuntimeException exception) {
                    client.shouldRenderBlockEntities.clear(i);
                    LogUtils.getLogger().warn("Cannot draw {} on a hat contraption", blockEntity.getBlockState(), exception);
                }
            }
        } finally {
            drawing = false;
        }
    }

    private HatContraptionParts() {}
}
