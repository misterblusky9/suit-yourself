package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.PhysicsHarnessItem;
import com.misterblusky9.suityourself.network.BodyPosePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

import java.util.Map;
import java.util.WeakHashMap;

public final class BodyPoses {
    public static final double STANDING_WIDTH = 0.6D;
    public static final double STANDING_HEIGHT = 1.8D;
    public static final double STANDING_EYE = 1.62D;
    public static final double PIVOT = STANDING_HEIGHT / 2.0D;
    private static final Map<Entity, Quaterniond[]> SERVER = new WeakHashMap<>();
    private static final Map<Entity, Quaterniond[]> CLIENT = new WeakHashMap<>();
    private static final float HEAD_STEP = 0.2F;
    private static final Map<Entity, float[]> SERVER_HEADS = new WeakHashMap<>();
    private static final Map<Entity, float[]> CLIENT_HEADS = new WeakHashMap<>();

    private static Map<Entity, Quaterniond[]> of(Entity entity) {
        return entity.level().isClientSide ? CLIENT : SERVER;
    }

    public static @Nullable Quaterniond get(Entity entity) {
        if (!(entity instanceof Player)) return null;
        Map<Entity, Quaterniond[]> poses = of(entity);
        if (poses.isEmpty()) return null;
        Quaterniond[] pose = poses.get(entity);
        return pose == null ? null : new Quaterniond(pose[1]);
    }

    public static @Nullable Quaterniond get(Entity entity, float partialTick) {
        if (!(entity instanceof Player)) return null;
        Map<Entity, Quaterniond[]> poses = of(entity);
        if (poses.isEmpty()) return null;
        Quaterniond[] pose = poses.get(entity);
        if (pose == null) return null;
        return new Quaterniond(pose[0]).slerp(pose[1], partialTick).normalize();
    }

    public static void set(Entity entity, @Nullable Quaterniondc orientation) {
        Map<Entity, Quaterniond[]> poses = of(entity);
        if (orientation == null) {
            poses.remove(entity);
            return;
        }
        Quaterniond[] pose = poses.get(entity);
        if (pose == null) poses.put(entity, new Quaterniond[] {new Quaterniond(orientation), new Quaterniond(orientation)});
        else {
            pose[0].set(pose[1]);
            pose[1].set(orientation);
        }
    }

    public static float headFreedom(Entity entity, float partialTick) {
        if (!(entity instanceof Player)) return 1.0F;
        Map<Entity, float[]> heads = entity.level().isClientSide ? CLIENT_HEADS : SERVER_HEADS;
        if (heads.isEmpty()) return 1.0F;
        float[] held = heads.get(entity);
        return held == null ? 1.0F : 1.0F - Mth.lerp(partialTick, held[0], held[1]);
    }

    private static void holdHead(Player player) {
        Map<Entity, float[]> heads = player.level().isClientSide ? CLIENT_HEADS : SERVER_HEADS;
        boolean posed = get(player) != null;
        float[] held = heads.get(player);
        if (held == null) {
            if (!posed) return;
            held = new float[2];
            heads.put(player, held);
        }
        held[0] = held[1];
        held[1] = Mth.clamp(held[1] + (posed ? HEAD_STEP : -HEAD_STEP), 0.0F, 1.0F);
        if (held[0] == 0.0F && held[1] == 0.0F) heads.remove(player);
    }

    public static double scale(Entity entity) {
        EntityDimensions dimensions = entity.getDimensions(entity.getPose());
        double scale = dimensions.width() / STANDING_WIDTH;
        return Double.isFinite(scale) && scale > 0.0D ? scale : 1.0D;
    }

    public static Vector3d centre(Entity entity) {
        Vec3 feet = entity.position();
        return new Vector3d(feet.x, feet.y + PIVOT * scale(entity), feet.z);
    }

    public static AABB box(Entity entity, Quaterniondc orientation) {
        double scale = scale(entity);
        double halfWidth = STANDING_WIDTH * 0.5D * scale;
        double halfHeight = STANDING_HEIGHT * 0.5D * scale;
        Vector3d x = orientation.transform(new Vector3d(halfWidth, 0.0D, 0.0D));
        Vector3d y = orientation.transform(new Vector3d(0.0D, halfHeight, 0.0D));
        Vector3d z = orientation.transform(new Vector3d(0.0D, 0.0D, halfWidth));
        double ex = Math.abs(x.x) + Math.abs(y.x) + Math.abs(z.x);
        double ey = Math.abs(x.y) + Math.abs(y.y) + Math.abs(z.y);
        double ez = Math.abs(x.z) + Math.abs(y.z) + Math.abs(z.z);
        Vector3d centre = centre(entity);
        return new AABB(centre.x - ex, centre.y - ey, centre.z - ez, centre.x + ex, centre.y + ey, centre.z + ez);
    }

    public static float eyeHeight(Entity entity, Quaterniondc orientation) {
        double scale = scale(entity);
        Vector3d head = orientation.transform(new Vector3d(0.0D, (STANDING_EYE - PIVOT) * scale, 0.0D));
        return (float) (PIVOT * scale + head.y);
    }

    public static Vector3d forward(Quaterniondc orientation) {
        return orientation.transform(new Vector3d(0.0D, 0.0D, 1.0D));
    }

    public static Vector3d head(Quaterniondc orientation) {
        return orientation.transform(new Vector3d(0.0D, 1.0D, 0.0D));
    }

    public static Vec3 heading(Entity entity, Vec3 look) {
        Quaterniond pose = get(entity);
        if (pose == null) return look;
        Vector3d head = head(pose);
        return new Vec3(head.x, head.y, head.z);
    }

    public static Quaterniond upright(double yawDegrees) {
        return new Quaterniond().rotationY(-Math.toRadians(yawDegrees));
    }

    public static double heading(Quaterniondc orientation, double fallback) {
        Vector3d forward = forward(orientation);
        if (forward.x * forward.x + forward.z * forward.z < 1.0E-6D) return fallback;
        return Math.toDegrees(Math.atan2(-forward.x, forward.z));
    }

    public static void accept(ServerPlayer player, @Nullable Quaterniond orientation) {
        if (orientation != null && (!PhysicsHarnessItem.worn(player) || !orientation.isFinite()
                || orientation.lengthSquared() < 1.0E-6D)) orientation = null;
        if (orientation != null) orientation.normalize();
        if (orientation == null && get(player) == null) return;
        publish(player, orientation);
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        holdHead(event.getEntity());
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (get(player) != null && !PhysicsHarnessItem.worn(player)) publish(player, null);
    }

    private static void publish(ServerPlayer player, @Nullable Quaterniond orientation) {
        set(player, orientation);
        player.setPos(player.getX(), player.getY(), player.getZ());
        PacketDistributor.sendToPlayersTrackingEntity(player, new BodyPosePayload(player.getId(), orientation));
    }

    private BodyPoses() {}
}
