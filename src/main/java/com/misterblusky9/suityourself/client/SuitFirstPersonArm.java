package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.Pieces;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

public final class SuitFirstPersonArm {
    public static void draw(PlayerRenderer renderer, PoseStack pose, MultiBufferSource buffers, int light,
                            AbstractClientPlayer player, ModelPart arm) {
        Bone.Part part = arm == renderer.getModel().rightArm ? Bone.Part.RIGHT_ARM
                : arm == renderer.getModel().leftArm ? Bone.Part.LEFT_ARM : null;
        if (part == null) return;
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        for (Bone bone : Pieces.mounts(chest)) {
            if (bone.part() != part) continue;
            pose.pushPose();
            arm.translateAndRotate(pose);
            HardPointModel.drawOnBone(pose, bone, chest, buffers, light, OverlayTexture.NO_OVERLAY);
            ClientSubLevel mirror = Pieces.token(chest, bone) == null ? null : BuildMirrors.shown(chest, bone);
            if (mirror != null) SuitLayer.drawOnBone(pose, bone, chest, mirror, buffers, light, partialTick);
            pose.popPose();
        }
    }

    private SuitFirstPersonArm() {}
}
