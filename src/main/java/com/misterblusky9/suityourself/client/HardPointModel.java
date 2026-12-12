package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.Bone;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;

public final class HardPointModel {
    private static final ModelResourceLocation MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "block/hardpoint"));
    private static final ModelResourceLocation PREPLACE = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "block/hardpoint_preplace"));

    public static void register(ModelEvent.RegisterAdditional event) {
        event.register(MODEL);
        event.register(PREPLACE);
    }

    public static void drawOnBone(PoseStack pose, Bone bone, MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(bone.centrePixels().x / 16.0, bone.centrePixels().y / 16.0, bone.centrePixels().z / 16.0);
        if (bone.part() != Bone.Part.HAND) pose.mulPose(new Quaternionf().rotateZ((float) Math.PI));
        pose.mulPose(new Quaternionf(bone.facing().turn()));
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        draw(pose, buffers, light, overlay);
        pose.popPose();
    }

    public static void draw(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        draw(MODEL, pose, buffers, light, overlay);
    }

    public static void drawPreplace(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        draw(PREPLACE, pose, buffers, light, overlay);
    }

    private static void draw(ModelResourceLocation location, PoseStack pose, MultiBufferSource buffers, int light,
                             int overlay) {
        Minecraft minecraft = Minecraft.getInstance();
        BakedModel model = minecraft.getModelManager().getModel(location);
        pose.pushPose();
        pose.translate(-0.5F, -0.5F, -0.5F);
        minecraft.getBlockRenderer().getModelRenderer().renderModel(pose.last(),
                buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model, 1.0F, 1.0F, 1.0F, light, overlay,
                ModelData.EMPTY, RenderType.cutout());
        pose.popPose();
    }

    private HardPointModel() {}
}
