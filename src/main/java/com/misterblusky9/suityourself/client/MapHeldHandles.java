package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Handle;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemStack;

public final class MapHeldHandles {
    private static final float MAP_WIDTH = 0.38F * 142.0F / 128.0F;
    private static final float TIN_WIDTH = 14.0F / 16.0F;
    private static final float SIZE = MAP_WIDTH / TIN_WIDTH;
    private static final double FLOOR = 1.0 / 16.0 - 0.5;

    public static boolean is(ItemStack stack) {
        return Handle.of(stack) == Handle.PIE_TIN;
    }

    public static void render(PoseStack pose, MultiBufferSource buffers, int light, ItemStack stack) {
        pose.pushPose();
        pose.scale(SIZE, SIZE, SIZE);
        pose.mulPose(Axis.XP.rotationDegrees(90.0F));
        pose.translate(0.0, -FLOOR, 0.0);
        HandleRendering.drawOnMap(stack, Handle.PIE_TIN, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    private MapHeldHandles() {}
}
