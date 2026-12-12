package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Pieces;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3d;

public final class SuitLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    private static final EquipmentSlot[] ARMOR = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
            EquipmentSlot.FEET};

    public SuitLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffers, int light, T entity, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        for (BuildMirrors.Piece piece : BuildMirrors.pieces(entity)) {
            Bone bone = piece.bone();
            if (bone == Bone.HEAD) continue;
            ItemStack stack = piece.stack();
            ClientSubLevel mirror = BuildMirrors.get(stack, bone);
            if (mirror == null) continue;
            pose.pushPose();
            toBone(pose, bone, piece.arm());
            drawOnBone(pose, bone, stack, mirror, buffers, light, partialTick);
            pose.popPose();
        }
        for (EquipmentSlot slot : ARMOR) {
            for (Bone bone : Pieces.mounts(entity.getItemBySlot(slot))) {
                pose.pushPose();
                toBone(pose, bone, null);
                HardPointModel.drawOnBone(pose, bone, buffers, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }

    public static void drawOnBone(PoseStack pose, Bone bone, ItemStack stack, ClientSubLevel mirror,
                                  MultiBufferSource buffers, int light, float partialTick) {
        pose.pushPose();
        Vector3d centre = bone.centrePixels().div(16.0);
        pose.translate(centre.x, centre.y, centre.z);
        if (bone.part() != Bone.Part.HAND) pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
        pose.mulPose(new Quaternionf(bone.facing().turn()));
        float scale = (float) BuildSites.gridScale(stack, bone);
        pose.scale(scale, scale, scale);
        HatRendering.pullToCamera(pose);
        int[] offset = Pieces.offset(stack, bone);
        Vector3d point = BuildSites.rotationPoint(mirror, bone, new Vector3d(offset[0], offset[1], offset[2]), stack);
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
        HatRendering.drawHat(Pieces.token(stack, bone), mirror, point, HatStandBlockEntity.NameEgg.NONE,
                stack.hasFoil(), pose, buffers, light, OverlayTexture.NO_OVERLAY, partialTick);
        pose.popPose();
    }

    private void toBone(PoseStack pose, Bone bone, HumanoidArm arm) {
        M model = getParentModel();
        switch (bone.part()) {
            case BODY -> model.body.translateAndRotate(pose);
            case RIGHT_ARM -> model.rightArm.translateAndRotate(pose);
            case LEFT_ARM -> model.leftArm.translateAndRotate(pose);
            case RIGHT_LEG -> model.rightLeg.translateAndRotate(pose);
            case LEFT_LEG -> model.leftLeg.translateAndRotate(pose);
            case HAND -> {
                HumanoidArm side = arm == null ? HumanoidArm.RIGHT : arm;
                model.translateToHand(side, pose);
                pose.mulPose(Axis.XP.rotationDegrees(-90.0F));
                pose.mulPose(Axis.YP.rotationDegrees(180.0F));
                pose.translate((side == HumanoidArm.LEFT ? -1.0F : 1.0F) / 16.0F, 0.125F, -0.625F);
            }
            case HEAD -> model.head.translateAndRotate(pose);
        }
    }
}
