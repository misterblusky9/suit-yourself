package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.PieceKind;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.item.ModDataComponents;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.ClientHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.List;


public final class ArmorItemRendering {
    private static final float HARD_POINT_HALF = 1.0F;
    private static @Nullable EntityModelSet baked;
    private static HumanoidModel<LivingEntity> figure;

    public static boolean shows(ItemStack stack) {
        PieceKind kind = PieceKind.of(stack);
        return (kind == PieceKind.HEAD || kind == PieceKind.CHEST || kind == PieceKind.LEGS || kind == PieceKind.FEET)
                && !Pieces.mounts(stack).isEmpty() && ArmorDrawing.canDraw(stack);
    }

    public static boolean renderItem(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
        if (!shows(stack) || !stack.getOrDefault(ModDataComponents.CUSTOM_SPRITE.get(), true)) return false;
        models();
        float[] box = bounds(stack);
        pose.pushPose();
        if (context == ItemDisplayContext.GUI) fit(pose, context, leftHand, box);
        ClientHooks.handleCameraTransforms(pose,
                Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(Items.PLAYER_HEAD),
                context, leftHand);
        content(pose, box);
        draw(stack, pose, buffers, light);
        pose.popPose();
        return true;
    }

    public static boolean renderOnDepot(ItemStack stack, int angle, PoseStack pose, MultiBufferSource buffers,
                                        int light) {
        if (!shows(stack) || !stack.getOrDefault(ModDataComponents.CUSTOM_SPRITE.get(), true)) return false;
        models();
        float[] box = bounds(stack);
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        pose.translate(0.0F, box[4] / 16.0F, 0.0F);
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(-(box[0] + box[3]) / 32.0F, 0.0F, -(box[2] + box[5]) / 32.0F);
        draw(stack, pose, buffers, light);
        pose.popPose();
        return true;
    }

    private static void content(PoseStack pose, float[] box) {
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.scale(-1.0F, -1.0F, 1.0F);
        pose.translate(-(box[0] + box[3]) / 32.0F, -(box[1] + box[4]) / 32.0F, -(box[2] + box[5]) / 32.0F);
    }

    private static void fit(PoseStack pose, ItemDisplayContext context, boolean leftHand, float[] box) {
        PoseStack probe = new PoseStack();
        ClientHooks.handleCameraTransforms(probe,
                Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(Items.PLAYER_HEAD),
                context, leftHand);
        content(probe, box);
        Matrix4f matrix = probe.last().pose();
        float[] seen = {Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE, -Float.MAX_VALUE};
        for (int corner = 0; corner < 8; corner++) {
            Vector3f point = matrix.transformPosition(
                    ((corner & 1) == 0 ? box[0] : box[3]) / 16.0F,
                    ((corner & 2) == 0 ? box[1] : box[4]) / 16.0F,
                    ((corner & 4) == 0 ? box[2] : box[5]) / 16.0F, new Vector3f());
            seen[0] = Math.min(seen[0], point.x);
            seen[1] = Math.min(seen[1], point.y);
            seen[2] = Math.max(seen[2], point.x);
            seen[3] = Math.max(seen[3], point.y);
        }
        float size = Math.max(seen[2] - seen[0], seen[3] - seen[1]);
        if (size <= 1.0F) return;
        float scale = 1.0F / size;
        pose.scale(scale, scale, scale);
        pose.translate(-(seen[0] + seen[2]) / 2.0F, -(seen[1] + seen[3]) / 2.0F, 0.0F);
    }

    private static void draw(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        ArmorDrawing.draw(List.of(stack), figure, pose, buffers, light, partialTick);
        ClientSubLevel hat = BuildHostBlockEntity.token(stack) == null ? null : BuildMirrors.get(stack, Bone.HEAD);
        if (hat != null) {
            pose.pushPose();
            figure.head.translateAndRotate(pose);
            SuitLayer.drawOnBone(pose, Bone.HEAD, stack, hat, buffers, light, partialTick);
            pose.popPose();
        }
        for (Bone bone : Pieces.mounts(stack)) {
            pose.pushPose();
            ArmorDrawing.part(figure, bone.part()).translateAndRotate(pose);
            HardPointModel.drawOnBone(pose, bone, buffers, light, OverlayTexture.NO_OVERLAY);
            ClientSubLevel mirror = Pieces.token(stack, bone) == null ? null : BuildMirrors.get(stack, bone);
            if (mirror != null) SuitLayer.drawOnBone(pose, bone, stack, mirror, buffers, light, partialTick);
            pose.popPose();
        }
    }

    private static float[] bounds(ItemStack stack) {
        PieceKind kind = PieceKind.of(stack);
        float[] box = switch (kind) {
            case CHEST -> new float[] {-9.0F, -1.0F, -3.0F, 9.0F, 13.0F, 3.0F};
            case LEGS -> new float[] {-4.5F, -0.5F, -2.5F, 4.5F, 24.4F, 2.5F};
            case HEAD -> new float[] {-5.0F, -9.0F, -5.0F, 5.0F, 1.0F, 5.0F};
            default -> new float[] {-4.8F, 17.0F, -2.9F, 4.8F, 24.9F, 2.9F};
        };
        if (ArmorDrawing.wings(stack)) {
            include(box, new Vector3f(-12.0F, -1.0F, -3.0F));
            include(box, new Vector3f(12.0F, 21.0F, 11.0F));
        }
        for (Bone bone : Pieces.mounts(stack)) {
            Matrix4f matrix = bone(bone);
            for (int corner = 0; corner < 8; corner++)
                include(box, matrix.transformPosition((corner & 1) == 0 ? -HARD_POINT_HALF : HARD_POINT_HALF,
                        (corner & 2) == 0 ? -HARD_POINT_HALF : HARD_POINT_HALF,
                        (corner & 4) == 0 ? -HARD_POINT_HALF : HARD_POINT_HALF, new Vector3f()));
            ClientSubLevel mirror = Pieces.token(stack, bone) == null ? null : BuildMirrors.get(stack, bone);
            BoundingBox3ic plot = mirror == null ? null : mirror.getPlot().getBoundingBox();
            if (plot == null) continue;
            int[] offset = Pieces.offset(stack, bone);
            Vector3d point = BuildSites.rotationPoint(mirror, bone, new Vector3d(offset[0], offset[1], offset[2]), stack);
            float scale = (float) (BuildSites.gridScale(stack, bone) * 16.0);
            matrix.scale(scale);
            for (int corner = 0; corner < 8; corner++)
                include(box, matrix.transformPosition(
                        (float) (((corner & 1) == 0 ? plot.minX() : plot.maxX() + 1) - point.x),
                        (float) (((corner & 2) == 0 ? plot.minY() : plot.maxY() + 1) - point.y),
                        (float) (((corner & 4) == 0 ? plot.minZ() : plot.maxZ() + 1) - point.z), new Vector3f()));
        }
        return box;
    }

    private static Matrix4f bone(Bone bone) {
        ModelPart part = ArmorDrawing.part(figure, bone.part());
        Vector3d centre = bone.centrePixels();
        Matrix4f matrix = new Matrix4f().translate(part.x, part.y, part.z)
                .rotateZYX(part.zRot, part.yRot, part.xRot)
                .translate((float) centre.x, (float) centre.y, (float) centre.z);
        if (bone.part() != Bone.Part.HAND) matrix.rotateZ((float) Math.PI);
        return matrix.rotate(new Quaternionf(bone.facing().turn()));
    }

    private static void include(float[] box, Vector3f point) {
        box[0] = Math.min(box[0], point.x);
        box[1] = Math.min(box[1], point.y);
        box[2] = Math.min(box[2], point.z);
        box[3] = Math.max(box[3], point.x);
        box[4] = Math.max(box[4], point.y);
        box[5] = Math.max(box[5], point.z);
    }

    private static void models() {
        EntityModelSet models = Minecraft.getInstance().getEntityModels();
        if (baked == models) return;
        baked = models;
        figure = new HumanoidModel<>(models.bakeLayer(ModelLayers.PLAYER));
        figure.young = false;
    }

    private ArmorItemRendering() {}
}
