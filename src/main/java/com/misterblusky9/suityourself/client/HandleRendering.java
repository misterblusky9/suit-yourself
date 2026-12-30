package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.Aiming;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.HeldBuilds;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.WearerRig;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.model.ItemTransform;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Vector3f;

public final class HandleRendering {
    private static final float PIXEL = 1.0F / 16.0F;
    private static final float GUN_REACH = 0.15F;
    private static boolean drawingArm;

    public static boolean renderItem(ItemStack stack, Handle handle, ItemDisplayContext context, boolean leftHand,
                                     PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
            return true;
        Minecraft minecraft = Minecraft.getInstance();
        HumanoidArm raised = !context.firstPerson() || minecraft.player == null ? null : HeldBuilds.raised(minecraft.player);
        BakedModel model = raised != null && leftHand == (raised == HumanoidArm.LEFT) && handle.shields()
                ? HandleModel.raised(handle) : HandleModel.model(handle);
        double[] box = handle.extent();
        boolean built = !context.firstPerson() && include(stack, handle, box);
        double[] bare = handle.extent();
        float fit = 1.0F;
        pose.pushPose();
        if (context.firstPerson() && handle.aimed()) {
            pose.translate(0.0F, 0.0F, -GUN_REACH);
            raise(model, handle, leftHand, pose);
            drawArm(leftHand, pose, buffers, light);
        }
        if (built && context == ItemDisplayContext.GUI) fit = fit(model.getTransforms().getTransform(context), handle, bare, box, pose);
        model.applyTransform(context, pose, leftHand);
        toOrigin(handle, pose);
        if (built) {
            Vector3d centre = centre(bare);
            Vector3d frame = centre(box);
            pose.translate(centre.x, centre.y, centre.z);
            pose.scale(fit, fit, fit);
            pose.translate(-frame.x, -frame.y, -frame.z);
        }
        boolean pressed = context.firstPerson() && minecraft.player != null
                && TriggerClient.pressed(minecraft.player, leftHand ? HumanoidArm.LEFT : HumanoidArm.RIGHT);
        draw(stack, handle, pressed, context.firstPerson(), pose, buffers, light, overlay);
        pose.popPose();
        return true;
    }

    private static void raise(BakedModel model, Handle handle, boolean leftHand, PoseStack pose) {
        Aiming aiming = ScopeView.aiming(leftHand ? HumanoidArm.LEFT : HumanoidArm.RIGHT,
                Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        if (aiming == null || aiming.sight().scoped()) return;
        pose.pushPose();
        model.applyTransform(leftHand ? ItemDisplayContext.FIRST_PERSON_LEFT_HAND : ItemDisplayContext.FIRST_PERSON_RIGHT_HAND,
                pose, leftHand);
        toOrigin(handle, pose);
        Vector3f by = ScopeView.toEye(pose, aiming);
        pose.popPose();
        ScopeView.shift(pose, by);
    }

    private static void drawArm(boolean leftHand, PoseStack pose, MultiBufferSource buffers, int light) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isInvisible()
                || !(minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) return;
        pose.pushPose();
        pose.translate(leftHand ? 0.56F : -0.56F, 0.52F, 0.72F);
        pose.mulPose(new Matrix4f(WearerRig.gunArmInView(leftHand ? HumanoidArm.LEFT : HumanoidArm.RIGHT)));
        drawingArm = true;
        try {
            if (leftHand) renderer.renderLeftHand(pose, buffers, light, player);
            else renderer.renderRightHand(pose, buffers, light, player);
        } finally {
            drawingArm = false;
            pose.popPose();
        }
    }

    public static void drawOnMap(ItemStack stack, Handle handle, PoseStack pose, MultiBufferSource buffers, int light,
                                 int overlay) {
        pose.pushPose();
        toOrigin(handle, pose);
        draw(stack, handle, false, true, pose, buffers, light, overlay);
        pose.popPose();
    }

    private static void toOrigin(Handle handle, PoseStack pose) {
        pose.translate((handle.origin().x() - 8.0) * PIXEL, (handle.origin().y() - 8.0) * PIXEL,
                (handle.origin().z() - 8.0) * PIXEL);
        pose.scale(PIXEL, PIXEL, PIXEL);
    }

    private static boolean include(ItemStack stack, Handle handle, double[] box) {
        Bone bone = Handle.bone(stack);
        ClientSubLevel mirror = BuildMirrors.shown(stack, bone);
        double[] bounds = mirror == null ? null : IconBox.of(Pieces.token(stack, bone), mirror);
        if (bounds == null) return false;
        Vector3d point = point(mirror, stack, bone);
        Vector3d mount = handle.mount(bone);
        Quaterniond turn = bone.facing().turn().mul(Pieces.turn(stack, bone));
        for (int corner = 0; corner < 8; corner++) {
            Vector3d at = turn.transform(new Vector3d(bounds[(corner & 1) * 3], bounds[(corner >> 1 & 1) * 3 + 1],
                    bounds[(corner >> 2 & 1) * 3 + 2]).sub(point).mul(handle.size(bone))).add(mount);
            for (int axis = 0; axis < 3; axis++) {
                box[axis] = Math.min(box[axis], at.get(axis));
                box[axis + 3] = Math.max(box[axis + 3], at.get(axis));
            }
        }
        return true;
    }

    private static Vector3d centre(double[] box) {
        return new Vector3d((box[0] + box[3]) / 2.0, (box[1] + box[4]) / 2.0, (box[2] + box[5]) / 2.0);
    }

    private static float fit(ItemTransform transform, Handle handle, double[] bare, double[] box, PoseStack pose) {
        Quaternionf turn = new Quaternionf().rotationXYZ((float) Math.toRadians(transform.rotation.x()),
                (float) Math.toRadians(transform.rotation.y()), (float) Math.toRadians(transform.rotation.z()));
        double[] seen = span(turn, box);
        double size = PIXEL * transform.scale.x();
        float fit = (float) Math.min(1.0, 1.0 / (Math.max(seen[0], seen[1]) * size));
        Vector3d centre = turn.transform(centre(bare).add(handle.origin()).sub(8.0, 8.0, 8.0).mul(size))
                .add(transform.translation.x(), transform.translation.y(), transform.translation.z());
        double spareX = Math.max(0.0, 1.0 - seen[0] * size * fit) / 2.0;
        double spareY = Math.max(0.0, 1.0 - seen[1] * size * fit) / 2.0;
        pose.translate(Mth.clamp(centre.x, -spareX, spareX) - centre.x, Mth.clamp(centre.y, -spareY, spareY) - centre.y, 0.0);
        return fit;
    }

    private static double[] span(Quaternionf turn, double[] box) {
        double[] range = {Double.MAX_VALUE, -Double.MAX_VALUE, Double.MAX_VALUE, -Double.MAX_VALUE};
        for (int corner = 0; corner < 8; corner++) {
            Vector3d point = turn.transform(new Vector3d(box[(corner & 1) * 3], box[(corner >> 1 & 1) * 3 + 1],
                    box[(corner >> 2 & 1) * 3 + 2]));
            range[0] = Math.min(range[0], point.x);
            range[1] = Math.max(range[1], point.x);
            range[2] = Math.min(range[2], point.y);
            range[3] = Math.max(range[3], point.y);
        }
        return new double[] {range[1] - range[0], range[3] - range[2]};
    }

    private static Vector3d point(ClientSubLevel mirror, ItemStack stack, Bone bone) {
        int[] offset = Pieces.offset(stack, bone);
        return BuildSites.rotationPoint(mirror, bone, new Vector3d(offset[0], offset[1], offset[2]), stack);
    }

    public static void drawHandle(ItemStack stack, Handle handle, boolean pressed, PoseStack pose, MultiBufferSource buffers,
                                  int light, int overlay) {
        HandleModel.draw(stack, handle, pressed, pose, buffers, light, overlay);
        Bone bone = Handle.bone(stack);
        if (!bone.hardPoint() || !Pieces.mounted(stack, bone)) return;
        pose.pushPose();
        toMount(handle, bone, pose);
        HardPointModel.draw(HardPointModel.shafted(stack, bone), pose, buffers, light, overlay);
        pose.popPose();
    }

    private static void toMount(Handle handle, Bone bone, PoseStack pose) {
        Vector3d mount = handle.mount(bone);
        pose.translate(mount.x, mount.y, mount.z);
        pose.mulPose(new Quaternionf(bone.facing().turn()));
        float size = (float) handle.size(bone);
        pose.scale(size, size, size);
    }

    private static void draw(ItemStack stack, Handle handle, boolean pressed, boolean clickable, PoseStack pose,
                             MultiBufferSource buffers, int light, int overlay) {
        drawHandle(stack, handle, pressed, pose, buffers, light, overlay);
        Bone bone = Handle.bone(stack);
        ClientSubLevel mirror = BuildMirrors.shown(stack, bone);
        if (mirror == null || mirror.getPlot().getBoundingBox() == null) return;
        Vector3d point = point(mirror, stack, bone);
        pose.pushPose();
        toMount(handle, bone, pose);
        pose.mulPose(new Quaternionf(Pieces.turn(stack, bone)));
        if (clickable) HeldBuildRendering.remember(Pieces.token(stack, bone), mirror, point, pose);
        HatRendering.pullToCamera(pose);
        HatRendering.drawHat(Pieces.token(stack, bone), mirror, point, HatStandBlockEntity.NameEgg.NONE,
                stack.hasFoil(), pose, buffers, light, overlay,
                Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        pose.popPose();
    }

    public static boolean holds(LivingEntity entity) {
        return Handle.of(entity.getMainHandItem()) != null || Handle.of(entity.getOffhandItem()) != null;
    }

    public static ItemStack inArm(LivingEntity entity, HumanoidArm arm) {
        return arm == entity.getMainArm() ? entity.getMainHandItem() : entity.getOffhandItem();
    }

    public static void drawInHand(LivingEntity entity, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers,
                                  int light, float partialTick) {
        ItemStack stack = inArm(entity, arm);
        Handle handle = Handle.of(stack);
        boolean raised = HeldBuilds.raised(entity) == arm;
        Vector3d hand = handle.hand(arm, raised).div(16.0);
        float scale = (float) handle.scale();
        pose.translate(hand.x, hand.y, hand.z);
        if (handle.aimed())
            pose.mulPose(new Quaternionf(WearerRig.aim(WearerRig.State.of(entity, partialTick), arm)));
        pose.mulPose(new Quaternionf(handle.turn(arm, raised)));
        pose.scale(scale, scale, scale);
        Vector3dc palm = handle.palm();
        pose.translate(-palm.x(), -palm.y(), -palm.z());
        draw(stack, handle, TriggerClient.pressed(entity, arm), false, pose,
                buffers, light, OverlayTexture.NO_OVERLAY);
    }

    public static void aimArms(LivingEntity entity, HumanoidModel<?> model, float age) {
        if (drawingArm) {
            model.rightArm.setRotation(0.0F, 0.0F, 0.0F);
            model.leftArm.setRotation(0.0F, 0.0F, 0.0F);
            return;
        }
        HumanoidArm aiming = HeldBuilds.aiming(entity);
        if (aiming == null && !holds(entity)) return;
        WearerRig.State state = WearerRig.State.of(entity, Mth.clamp(age - entity.tickCount, 0.0F, 1.0F));
        if (!state.held().armed()) return;
        AnimationUtils.bobModelPart(model.rightArm, age, -1.0F);
        AnimationUtils.bobModelPart(model.leftArm, age, 1.0F);
        for (HumanoidArm arm : HumanoidArm.values()) {
            if (!state.held().gun(arm)) continue;
            var part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
            Vector3d turn = WearerRig.gunArm(state, arm);
            if (Handle.of(inArm(entity, arm)) != null) part.setRotation((float) turn.x, (float) turn.y, (float) turn.z);
            else if (arm != aiming) part.yRot += arm == HumanoidArm.RIGHT ? 0.4F : -0.4F;
        }
    }

    private HandleRendering() {}
}
