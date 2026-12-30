package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.ShaftedHardPointBlock;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

public final class HardPointModel {
    private static final ModelResourceLocation MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "block/hardpoint"));
    private static final ModelResourceLocation SHAFTED = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "block/hardpoint_shafted"));
    private static final ModelResourceLocation SHAFT = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "block/hardpoint_shaft"));
    private static final ModelResourceLocation PREPLACE = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "block/hardpoint_preplace"));

    public static void register(ModelEvent.RegisterAdditional event) {
        event.register(MODEL);
        event.register(PREPLACE);
        event.register(SHAFTED);
        event.register(SHAFT);
    }

    public static boolean shafted(ItemStack stack, Bone bone) {
        return Pieces.token(stack, bone) != null
                && shafted(BuildMirrors.shown(stack, bone), bone, Pieces.offset(stack, bone));
    }

    public static boolean shafted(BuildHostBlockEntity.Site site) {
        return site.hat() != null && shafted(BuildMirrors.get(site.hat()), site.bone(), site.offset());
    }

    private static boolean shafted(@Nullable ClientSubLevel mirror, Bone bone, int[] offset) {
        return mirror != null && ShaftedHardPointBlock.isShafted(
                mirror.getLevel().getBlockState(BuildSites.dummyOrigin(mirror, bone, offset)));
    }

    public static void drawOnBone(PoseStack pose, Bone bone, ItemStack stack, MultiBufferSource buffers, int light,
                                  int overlay) {
        pose.pushPose();
        pose.translate(bone.centrePixels().x / 16.0, bone.centrePixels().y / 16.0, bone.centrePixels().z / 16.0);
        if (bone.part() != Bone.Part.HAND) pose.mulPose(new Quaternionf().rotateZ((float) Math.PI));
        pose.mulPose(new Quaternionf(bone.facing().turn()));
        pose.scale(1.0F / 16.0F, 1.0F / 16.0F, 1.0F / 16.0F);
        draw(shafted(stack, bone), pose, buffers, light, overlay);
        pose.popPose();
    }

    public static void draw(boolean shafted, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        draw(shafted ? SHAFTED : MODEL, pose, buffers, light, overlay);
    }

    public static void drawShaft(PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        draw(SHAFT, pose, buffers, light, overlay);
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
