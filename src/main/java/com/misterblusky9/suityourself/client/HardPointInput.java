package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.MannequinBlock;
import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.suityourself.network.HardPointPayload;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Vector3d;

public final class HardPointInput {
    private static final double PICK_RADIUS = 6.0 / 16.0;
    private static final AABB[] PREPLACE_BOXES = {box(5.2, 5.2, -4.0, 10.53328, 10.53328, 16.0)};
    private static final AABB[] HARD_POINT_BOXES = {box(0.0, 0.0, 0.0, 16.0, 16.0, 4.0),
            box(5.2, 5.2, 4.0, 10.53328, 10.53328, 20.0)};

    private enum Mode { NONE, MOUNT, REMOVE }

    private static @Nullable BlockPos host;
    private static int target = -1;
    private static Mode mode = Mode.NONE;

    private static Mode mode(LocalPlayer player) {
        if (holds(player, InteractionHand.MAIN_HAND, Mode.MOUNT) || holds(player, InteractionHand.OFF_HAND, Mode.MOUNT))
            return Mode.MOUNT;
        if (holds(player, InteractionHand.MAIN_HAND, Mode.REMOVE) || holds(player, InteractionHand.OFF_HAND, Mode.REMOVE))
            return Mode.REMOVE;
        return Mode.NONE;
    }

    private static boolean holds(LocalPlayer player, InteractionHand hand, Mode wanted) {
        ItemStack stack = player.getItemInHand(hand);
        return wanted == Mode.MOUNT ? stack.getItem() instanceof HardPointItem : stack.is(ModItems.WRENCH.get());
    }

    private static boolean shows(Mode mode, BuildHostBlockEntity.Site site) {
        if (!site.bone().spot() || site.stack().isEmpty()) return false;
        boolean mounted = Pieces.mounted(site.stack(), site.bone());
        return mode == Mode.MOUNT ? !mounted && Pieces.mountable(site.stack(), site.bone())
                : mode == Mode.REMOVE && mounted;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        host = null;
        target = -1;
        mode = Mode.NONE;
        if (player == null || level == null || minecraft.screen != null) return;
        mode = mode(player);
        if (mode == Mode.NONE || !(minecraft.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        int preferred = -1;
        if (state.getBlock() instanceof MannequinBlock block) {
            host = block.hostPos(state, pos);
        } else {
            SubLevel subLevel = Sable.HELPER.getContaining(level, pos);
            if (subLevel == null) return;
            host = BuildMirrors.host(subLevel);
            preferred = BuildMirrors.hostSite(subLevel);
        }
        if (host == null || !(level.getBlockEntity(host) instanceof MannequinBlockEntity mannequin)) {
            host = null;
            return;
        }
        if (preferred >= 0) {
            BuildHostBlockEntity.Site site = mannequin.site(preferred);
            if (site != null && shows(mode, site)) target = preferred;
            return;
        }
        Vec3 at = hit.getLocation();
        double best = PICK_RADIUS * PICK_RADIUS;
        for (BuildHostBlockEntity.Site site : mannequin.sites()) {
            if (!shows(mode, site)) continue;
            double distance = centre(mannequin, site, 1.0F).distanceToSqr(at);
            if (distance > best) continue;
            best = distance;
            target = site.index();
        }
    }

    public static void onInteraction(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isUseItem() || host == null || target < 0) return;
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || !player.mayBuild()) return;
        boolean mount;
        if (holds(player, event.getHand(), Mode.MOUNT) && mode == Mode.MOUNT) mount = true;
        else if (holds(player, event.getHand(), Mode.REMOVE) && mode == Mode.REMOVE && player.isShiftKeyDown()) mount = false;
        else return;
        event.setCanceled(true);
        event.setSwingHand(true);
        PacketDistributor.sendToServer(new HardPointPayload(host, target, mount));
    }

    private static Vec3 centre(MannequinBlockEntity mannequin, BuildHostBlockEntity.Site site, float partialTick) {
        Vec3 local = mannequin.siteCentre(site, partialTick);
        BlockPos pos = mannequin.getBlockPos();
        return local.add(pos.getX(), pos.getY(), pos.getZ());
    }

    public static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (minecraft.options.hideGui || level == null || host == null || mode == Mode.NONE
                || !(level.getBlockEntity(host) instanceof MannequinBlockEntity mannequin)) return;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        ClientSubLevel parent = Sable.HELPER.getContaining(level, host) instanceof ClientSubLevel sub && !sub.isRemoved()
                ? sub : null;
        Vec3 eye = event.getCamera().getPosition();
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        int light = LevelRenderer.getLightColor(level, host);
        for (BuildHostBlockEntity.Site site : mannequin.sites()) {
            if (!shows(mode, site)) continue;
            boolean targeted = site.index() == target;
            if (mode == Mode.REMOVE && !targeted) continue;
            Vec3 local = centre(mannequin, site, partialTick);
            Vector3d at = new Vector3d(local.x, local.y, local.z);
            Quaterniond orientation = mannequin.siteOrientation(site, partialTick);
            double scale = HardPointItem.SCALE;
            if (parent != null) {
                Pose3dc parentPose = parent.renderPose(partialTick);
                parentPose.transformPosition(at);
                orientation = new Quaterniond(parentPose.orientation()).mul(orientation);
                scale *= parentPose.scale().x();
            }
            pose.pushPose();
            pose.translate(at.x - eye.x, at.y - eye.y, at.z - eye.z);
            pose.mulPose(new Quaternionf(orientation));
            pose.scale((float) scale, (float) scale, (float) scale);
            if (mode == Mode.MOUNT) HardPointModel.drawPreplace(pose, buffers, light, OverlayTexture.NO_OVERLAY);
            if (targeted) {
                VertexConsumer lines = buffers.getBuffer(RenderType.lines());
                for (AABB box : mode == Mode.MOUNT ? PREPLACE_BOXES : HARD_POINT_BOXES)
                    LevelRenderer.renderLineBox(pose, lines, box, 0.0F, 0.0F, 0.0F, 0.4F);
            }
            pose.popPose();
        }
        buffers.endBatch();
    }

    private static AABB box(double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        return new AABB(minX / 16.0 - 0.5, minY / 16.0 - 0.5, minZ / 16.0 - 0.5,
                maxX / 16.0 - 0.5, maxY / 16.0 - 0.5, maxZ / 16.0 - 0.5);
    }

    private HardPointInput() {}
}
