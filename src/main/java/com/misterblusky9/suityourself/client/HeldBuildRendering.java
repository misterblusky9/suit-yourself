package com.misterblusky9.suityourself.client;

import com.misterblusky9.pym.api.client.RenderFrame;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.HeldBuilds;
import com.misterblusky9.suityourself.build.WearerRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.ClientHooks;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class HeldBuildRendering {
    private static final float PLOT_BLOCK = 1.0F / 16.0F;
    private static final Vector3dc PLACE = new Vector3d(-0.27, 0.25, 0.13);
    private static long renderedFrame = -1L;
    private static List<HatFirstPersonRenderer.Drawn> drawn = new ArrayList<>();

    public static boolean holds(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (HeldBuilds.is(stack) && BuildMirrors.shown(stack, Handle.bone(stack)) != null) return true;
        }
        return false;
    }

    public static List<HatFirstPersonRenderer.Drawn> drawn() {
        return renderedFrame >= RenderFrame.frame() - 2 ? drawn : List.of();
    }

    public static boolean renderItem(ItemStack stack, ItemDisplayContext context, boolean leftHand, PoseStack pose,
                                     MultiBufferSource buffers, int light, int overlay) {
        if (context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND)
            return true;
        ClientSubLevel mirror = BuildMirrors.shown(stack, Bone.HAND);
        double[] bounds = mirror == null ? null : IconBox.of(BuildHostBlockEntity.token(stack), mirror);
        if (bounds == null) return true;
        Vector3d pivot = BuildSites.rotationPoint(mirror, Bone.HAND, BuildSites.offsetVector(stack), stack);
        boolean inHand = context.firstPerson();
        Vector3d frame = inHand ? pivot : new Vector3d((bounds[0] + bounds[3]) / 2.0,
                (bounds[1] + bounds[4]) / 2.0, (bounds[2] + bounds[5]) / 2.0);
        pose.pushPose();
        if (inHand) {
            pose.translate(leftHand ? -PLACE.x() : PLACE.x(), PLACE.y(), PLACE.z());
            pose.mulPose(new Quaternionf(HeldBuilds.turn(stack)));
            float scale = (float) (BuildSites.gridScale(stack, Bone.HAND) * WearerRig.PLAYER_MODEL);
            pose.scale(scale, scale, scale);
            remember(BuildHostBlockEntity.token(stack), mirror, pivot, pose);
        } else {
            HatSlotFit.apply(pose, context, leftHand, bounds, pivot, frame, false, 0.0F);
            ClientHooks.handleCameraTransforms(pose,
                    Minecraft.getInstance().getItemRenderer().getItemModelShaper().getItemModel(Items.PLAYER_HEAD),
                    context, leftHand);
            pose.translate(0.0F, -0.25F, 0.0F);
            pose.mulPose(Axis.YP.rotationDegrees(180.0F));
            pose.scale(PLOT_BLOCK, PLOT_BLOCK, PLOT_BLOCK);
        }
        HatRendering.pullToCamera(pose);
        HatRendering.drawHat(BuildHostBlockEntity.token(stack), mirror, frame, HatStandBlockEntity.NameEgg.NONE,
                stack.hasFoil(), pose, buffers, light, overlay,
                Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false));
        pose.popPose();
        return true;
    }

    static void remember(@Nullable UUID token, ClientSubLevel mirror, Vector3d pivot, PoseStack pose) {
        long frame = RenderFrame.frame();
        if (renderedFrame != frame) {
            renderedFrame = frame;
            drawn = new ArrayList<>();
        }
        drawn.addAll(HatFirstPersonRenderer.parts(token, mirror, pivot, pose));
    }

    private HeldBuildRendering() {}
}
