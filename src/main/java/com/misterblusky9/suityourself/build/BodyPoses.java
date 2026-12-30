package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.network.BodyPosePayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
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
    private static final double COLLISION_EPSILON = 1.0E-6D;
    private static final double ROTATION_STEP = Math.toRadians(5.0D);
    private static final double MAX_PUSH = 0.35D;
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

    public record CollisionResult(@Nullable Quaterniond orientation, boolean blocked) {}

    public static CollisionResult resolve(Player player, @Nullable Quaterniond requested) {
        Quaterniond previous = get(player);
        if (previous == null && requested == null) return new CollisionResult(null, false);
        if (player.isSpectator() || !player.isAlive()) {
            return new CollisionResult(null, false);
        }
        double budget = MAX_PUSH * scale(player);
        Vec3 offset = Vec3.ZERO;
        AABB current = previous == null ? player.getBoundingBox() : box(player, previous);
        Vec3 recovery = pushOut(player, current, current, budget);
        if (recovery != null) {
            offset = recovery;
            budget -= recovery.length();
            current = current.move(recovery);
        }

        Quaterniond accepted = previous;
        Quaterniond start = previous == null ? upright(player.yBodyRot) : previous;
        Quaterniond target = requested == null ? upright(player.yBodyRot) : requested;
        double angle = 2.0D * Math.acos(Math.min(1.0D, Math.abs(start.dot(target))));
        int steps = Math.max(1, (int) Math.ceil(angle / ROTATION_STEP));
        boolean blocked = false;
        for (int i = 1; i <= steps; i++) {
            Quaterniond next = new Quaterniond(start).slerp(target, (double) i / steps).normalize();
            AABB candidate = box(player, next).move(offset);
            Vec3 push = pushOut(player, current, candidate, budget);
            if (push == null) {
                blocked = true;
                break;
            }
            offset = offset.add(push);
            budget = Math.max(0.0D, budget - push.length());
            current = candidate.move(push);
            accepted = next;
        }

        if (!blocked && requested == null) {
            AABB vanilla = player.getDimensions(player.getPose()).makeBoundingBox(player.position()).move(offset);
            Vec3 push = pushOut(player, current, vanilla, budget);
            if (push == null) blocked = true;
            else {
                offset = offset.add(push);
                accepted = null;
            }
        }
        if (offset.lengthSqr() > 0.0D) {
            player.setPos(player.getX() + offset.x, player.getY() + offset.y, player.getZ() + offset.z);
        }
        return new CollisionResult(accepted, blocked);
    }

    private static boolean clear(Player player, AABB box) {
        return !player.level().getBlockCollisions(player, box.deflate(COLLISION_EPSILON)).iterator().hasNext();
    }

    private static @Nullable Vec3 pushOut(Player player, AABB current, AABB candidate, double budget) {
        if (clear(player, candidate)) return Vec3.ZERO;
        double[] distance = new double[6];
        for (VoxelShape shape : player.level().getBlockCollisions(player, candidate.deflate(COLLISION_EPSILON))) {
            for (AABB block : shape.toAabbs()) {
                if (!block.intersects(candidate.deflate(COLLISION_EPSILON))) continue;
                distance[0] = Math.max(distance[0], candidate.maxX - block.minX);
                distance[1] = Math.max(distance[1], block.maxX - candidate.minX);
                distance[2] = Math.max(distance[2], candidate.maxY - block.minY);
                distance[3] = Math.max(distance[3], block.maxY - candidate.minY);
                distance[4] = Math.max(distance[4], candidate.maxZ - block.minZ);
                distance[5] = Math.max(distance[5], block.maxZ - candidate.minZ);
            }
        }
        boolean currentClear = clear(player, current);
        Vec3 best = null;
        double bestLength = budget;
        for (int i = 0; i < distance.length; i++) {
            double length = distance[i] + COLLISION_EPSILON;
            if (distance[i] <= 0.0D || length > bestLength) continue;
            double signed = (i % 2 == 0 ? -length : length);
            Vec3 push = switch (i / 2) {
                case 0 -> new Vec3(signed, 0.0D, 0.0D);
                case 1 -> new Vec3(0.0D, signed, 0.0D);
                default -> new Vec3(0.0D, 0.0D, signed);
            };
            if (!clear(player, candidate.move(push))) continue;
            if (currentClear && !clear(player, current.expandTowards(push))) continue;
            if (!currentClear && !clear(player, current.move(push))) continue;
            best = push;
            bestLength = length;
        }
        return best;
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
        if (orientation != null && (!SuitDynamics.active(player) || !SuitDynamics.eligible(player) || !orientation.isFinite()
                || orientation.lengthSquared() < 1.0E-6D)) orientation = null;
        if (orientation != null) orientation.normalize();
        if (orientation == null && get(player) == null) return;
        publish(player, orientation);
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        holdHead(event.getEntity());
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (get(player) != null && (!SuitDynamics.active(player) || !SuitDynamics.eligible(player))) publish(player, null);
        SuitFlightState.tick(player);
    }

    private static void publish(ServerPlayer player, @Nullable Quaterniond orientation) {
        CollisionResult result = resolve(player, orientation);
        orientation = result.orientation();
        set(player, orientation);
        player.setPos(player.getX(), player.getY(), player.getZ());
        BodyPosePayload payload = new BodyPosePayload(player.getId(), orientation);
        PacketDistributor.sendToPlayersTrackingEntity(player, payload);
        if (result.blocked()) PacketDistributor.sendToPlayer(player, payload);
    }

    private BodyPoses() {}
}
