package com.misterblusky9.suityourself.compat.simulated.live.client;

import com.misterblusky9.suityourself.compat.simulated.live.LiveDiagrams;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import net.createmod.catnip.render.CachedBuffers;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Blocks;
import org.jetbrains.annotations.Nullable;

public final class LiveFace {
    private static final PartialModel SILVER = PartialModel.of(LiveDiagrams.id("diagram/silver_small"));
    private static final float SURFACE = 1.0F / 32.0F + 0.002F;
    private static final float BORDER = 1.0F / 16.0F;
    private static final float MAP_WIDTH = 0.38F * 142.0F / 128.0F;
    private static final int HELD_BLOCKS = 2;

    private LiveFace() {
    }

    static void registerModels() {
    }

    public static void renderHeld(InteractionHand hand, PoseStack poses, MultiBufferSource buffers, int light) {
        poses.pushPose();
        poses.scale(MAP_WIDTH, MAP_WIDTH, MAP_WIDTH);
        poses.mulPose(Axis.XP.rotationDegrees(90.0F));
        silver(poses, buffers, light);
        ink(Canvases.picture(hand, HELD_BLOCKS), poses, buffers, light);
        poses.popPose();
    }

    private static void silver(PoseStack poses, MultiBufferSource buffers, int light) {
        CachedBuffers.partial(SILVER, Blocks.AIR.defaultBlockState()).translate(-0.5F, -1.0F / 32.0F, -0.5F)
                .disableDiffuse().light(light).renderInto(poses, buffers.getBuffer(Sheets.solidBlockSheet()));
    }

    private static void ink(@Nullable ResourceLocation picture, PoseStack poses, MultiBufferSource buffers, int light) {
        if (picture == null) return;
        float half = 0.5F - BORDER;
        PoseStack.Pose pose = poses.last();
        VertexConsumer ink = buffers.getBuffer(RenderType.entityTranslucent(picture));
        corner(ink, pose, -half, -half, 0.0F, 1.0F, light);
        corner(ink, pose, -half, half, 0.0F, 0.0F, light);
        corner(ink, pose, half, half, 1.0F, 0.0F, light);
        corner(ink, pose, half, -half, 1.0F, 1.0F, light);
    }

    private static void corner(VertexConsumer ink, PoseStack.Pose pose, float x, float z, float u, float v, int light) {
        ink.addVertex(pose, x, SURFACE, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0.0F, 1.0F, 0.0F);
    }
}
