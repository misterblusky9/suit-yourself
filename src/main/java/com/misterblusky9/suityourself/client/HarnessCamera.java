package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourselfConfig;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.build.SuitDynamics;
import dev.ryanhcode.sable.SableClientConfig;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.jetbrains.annotations.Nullable;

public final class HarnessCamera {
    private static final float ZOOM_STEP = 0.725F;
    private static final float MAX_ZOOM = 4.0F;
    private static final float BASE_DISTANCE = 1.75F;
    private static final float MOUSE_DEGREES = 0.15F;
    private static final int MESSAGE_COLOUR = 0xAAAAAA;

    private enum Mode { NONE, LOCKED, UNLOCKED }

    private static Mode mode = Mode.NONE;
    private static final Quaterniond view = new Quaterniond();
    private static boolean posed;
    private static double localYaw;
    private static double localPitch;
    private static float zoom;
    private static float shownZoom;
    private static float lastZoom;
    private static double radius;

    public static CameraType cycle(CameraType current, CameraType next) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (!available(player)) {
            reset();
            return next;
        }
        if (mode == Mode.NONE && current == CameraType.THIRD_PERSON_BACK) {
            enter(player, Mode.LOCKED, "camera_type.sub_level_view");
            return CameraType.THIRD_PERSON_BACK;
        }
        if (mode == Mode.LOCKED) {
            enter(player, Mode.UNLOCKED, "camera_type.sub_level_view_unlocked");
            return CameraType.THIRD_PERSON_BACK;
        }
        if (mode == Mode.UNLOCKED) {
            reset();
            return CameraType.THIRD_PERSON_FRONT;
        }
        return next;
    }

    public static boolean active(@Nullable Entity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        return mode != Mode.NONE && entity == minecraft.player && available(minecraft.player)
                && minecraft.options.getCameraType() == CameraType.THIRD_PERSON_BACK;
    }

    public static boolean locked(@Nullable Entity entity) {
        return mode == Mode.LOCKED && posed && active(entity);
    }

    public static void tick(LocalPlayer player) {
        if (mode == Mode.NONE) return;
        if (!active(player)) {
            reset();
            return;
        }
        lastZoom = shownZoom;
        shownZoom = Mth.lerp(ZOOM_STEP, shownZoom, zoom);
        radius = radius(player);
    }

    public static boolean turn(LocalPlayer player, double yRot, double xRot) {
        if (mode != Mode.LOCKED || !posed || !active(player)) return false;
        localYaw += yRot * MOUSE_DEGREES;
        localPitch = Mth.clamp(localPitch + xRot * MOUSE_DEGREES, -90.0D, 90.0D);
        return true;
    }

    public static void angles(ViewportEvent.ComputeCameraAngles event, LocalPlayer player) {
        Quaterniond pose = mode == Mode.LOCKED ? BodyPoses.get(player, (float) event.getPartialTick()) : null;
        if (pose == null) {
            posed = false;
            view.set(frame(event.getYaw(), event.getPitch()));
            event.setRoll(0.0F);
            return;
        }
        if (!posed) {
            Vector3d look = new Quaterniond(pose).conjugate().mul(view).transform(new Vector3d(0.0D, 0.0D, -1.0D));
            localYaw = yaw(look);
            localPitch = pitch(look);
            posed = true;
        }
        view.set(pose).mul(frame(localYaw, localPitch)).normalize();
        Vector3d look = view.transform(new Vector3d(0.0D, 0.0D, -1.0D));
        double yaw = yaw(look);
        double pitch = pitch(look);
        Quaterniond level = frame(yaw, pitch);
        Vector3d up = view.transform(new Vector3d(0.0D, 1.0D, 0.0D));
        double roll = Math.toDegrees(Math.atan2(up.dot(level.transform(new Vector3d(1.0D, 0.0D, 0.0D))),
                up.dot(level.transform(new Vector3d(0.0D, 1.0D, 0.0D)))));
        aim(player, (float) yaw, (float) pitch);
        event.setYaw((float) yaw);
        event.setPitch((float) pitch);
        event.setRoll((float) roll);
    }

    public static Vec3 centre(Entity entity, float partialTick) {
        return new Vec3(Mth.lerp(partialTick, entity.xo, entity.getX()),
                Mth.lerp(partialTick, entity.yo, entity.getY()) + BodyPoses.PIVOT * BodyPoses.scale(entity),
                Mth.lerp(partialTick, entity.zo, entity.getZ()));
    }

    public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        if (!active(event.getCamera().getEntity())) return;
        float scale = event.getEntityScalingFactor();
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(true);
        float base = (float) Math.max(event.getDistance(), radius / scale);
        event.setDistance(base * (Mth.lerp(partialTick, lastZoom, shownZoom) + BASE_DISTANCE));
    }

    public static void onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.screen != null || !active(minecraft.player)) return;
        zoom = Mth.clamp((float) (zoom - event.getScrollDeltaY() * SableClientConfig.ZOOM_SENSITIVITY.get()), 0.0F, MAX_ZOOM);
        event.setCanceled(true);
    }

    public static void reset() {
        mode = Mode.NONE;
        posed = false;
        zoom = 0.0F;
        shownZoom = 0.0F;
        lastZoom = 0.0F;
        radius = 0.0D;
    }

    private static boolean available(@Nullable LocalPlayer player) {
        return SuitYourselfConfig.suitCamera() && player != null && Minecraft.getInstance().getCameraEntity() == player && !player.isPassenger()
                && SuitDynamics.active(player);
    }

    private static void enter(LocalPlayer player, Mode next, String message) {
        mode = next;
        posed = false;
        view.set(frame(player.getYRot(), player.getXRot()));
        radius = radius(player);
        player.displayClientMessage(Component.translatable(message).withColor(MESSAGE_COLOUR), true);
    }

    private static double radius(LocalPlayer player) {
        double largest = 0.0D;
        for (ClientSubLevel part : BuildMirrors.openParts()) {
            if (BuildMirrors.wearerOf(part) != player) continue;
            BoundingBox3ic box = part.getPlot().getBoundingBox();
            Vector3d size = new Vector3d(box.maxX() - box.minX(), box.maxY() - box.minY(), box.maxZ() - box.minZ());
            largest = Math.max(largest, size.length() * 0.5D * part.logicalPose().scale().x());
        }
        return largest;
    }

    private static void aim(LocalPlayer player, float yaw, float pitch) {
        float yawChange = Mth.wrapDegrees(yaw - player.getYRot());
        float pitchChange = pitch - player.getXRot();
        player.setYRot(player.getYRot() + yawChange);
        player.setXRot(pitch);
        player.yRotO += yawChange;
        player.xRotO = Mth.clamp(player.xRotO + pitchChange, -90.0F, 90.0F);
        player.yBob += yawChange;
        player.yBobO += yawChange;
        player.xBob += pitchChange;
        player.xBobO += pitchChange;
    }

    private static Quaterniond frame(double yaw, double pitch) {
        return new Quaterniond().rotationYXZ(Math.PI - Math.toRadians(yaw), -Math.toRadians(pitch), 0.0D);
    }

    private static double yaw(Vector3d look) {
        return Math.toDegrees(Math.atan2(-look.x, look.z));
    }

    private static double pitch(Vector3d look) {
        return Math.toDegrees(Math.atan2(-look.y, Math.sqrt(look.x * look.x + look.z * look.z)));
    }

    private HarnessCamera() {}
}
