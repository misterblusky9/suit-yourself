package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.HeldBuilds;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.WearerRig;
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
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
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
        if (!HatRendering.buildsHidden) for (BuildMirrors.Piece piece : BuildMirrors.pieces(entity)) {
            Bone bone = piece.bone();
            ItemStack stack = piece.stack();
            if (bone == Bone.HEAD || Handle.of(stack) != null) continue;
            ClientSubLevel mirror = BuildMirrors.shown(stack, bone);
            if (mirror == null) continue;
            pose.pushPose();
            toBone(pose, bone, piece.arm());
            drawOnBone(pose, bone, stack, mirror, buffers, light, partialTick, bone == Bone.HAND
                    ? WearerRig.aim(WearerRig.State.of(entity, partialTick), piece.arm()) : new Quaterniond());
            pose.popPose();
        }
        if (HandleRendering.holds(entity)) for (HumanoidArm arm : HumanoidArm.values()) {
            if (Handle.of(HandleRendering.inArm(entity, arm)) == null) continue;
            pose.pushPose();
            toBone(pose, Bone.HAND, arm);
            HandleRendering.drawInHand(entity, arm, pose, buffers, light, partialTick);
            pose.popPose();
        }
        for (EquipmentSlot slot : ARMOR) {
            ItemStack armor = entity.getItemBySlot(slot);
            for (Bone bone : Pieces.mounts(armor)) {
                pose.pushPose();
                toBone(pose, bone, null);
                HardPointModel.drawOnBone(pose, bone, armor, buffers, light, OverlayTexture.NO_OVERLAY);
                pose.popPose();
            }
        }
    }

    public static void drawOnBone(PoseStack pose, Bone bone, ItemStack stack, ClientSubLevel mirror,
                                  MultiBufferSource buffers, int light, float partialTick) {
        drawOnBone(pose, bone, stack, mirror, buffers, light, partialTick, new Quaterniond());
    }

    private static void drawOnBone(PoseStack pose, Bone bone, ItemStack stack, ClientSubLevel mirror,
                                   MultiBufferSource buffers, int light, float partialTick, Quaterniondc aim) {
        pose.pushPose();
        Vector3d point = placeOnBone(pose, bone, stack, mirror, aim);
        if (buffers instanceof MultiBufferSource.BufferSource source) source.endBatch();
        HatRendering.drawHat(Pieces.token(stack, bone), mirror, point, HatStandBlockEntity.NameEgg.NONE,
                stack.hasFoil(), pose, buffers, light, OverlayTexture.NO_OVERLAY, partialTick);
        pose.popPose();
    }

    public static Vector3d placeOnBone(PoseStack pose, Bone bone, ItemStack stack, ClientSubLevel mirror) {
        return placeOnBone(pose, bone, stack, mirror, new Quaterniond());
    }

    private static Vector3d placeOnBone(PoseStack pose, Bone bone, ItemStack stack, ClientSubLevel mirror,
                                        Quaterniondc aim) {
        Vector3d centre = bone.centrePixels().div(16.0);
        pose.translate(centre.x, centre.y, centre.z);
        if (bone.part() != Bone.Part.HAND) pose.mulPose(Axis.ZP.rotationDegrees(180.0F));
        pose.mulPose(new Quaternionf(bone.facing().turn().mul(Pieces.turn(stack, bone))));
        if (bone == Bone.HAND) pose.mulPose(new Quaternionf(aim).mul(new Quaternionf(HeldBuilds.turn(stack))));
        float scale = (float) BuildSites.gridScale(stack, bone);
        pose.scale(scale, scale, scale);
        HatRendering.pullToCamera(pose);
        int[] offset = Pieces.offset(stack, bone);
        return BuildSites.rotationPoint(mirror, bone, new Vector3d(offset[0], offset[1], offset[2]), stack);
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
