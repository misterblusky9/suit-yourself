package com.misterblusky9.suityourself.build;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.suityourself.mixin.ServerGamePacketListenerAccessor;
import com.misterblusky9.suityourself.network.HardPointPushPayload;
import dev.ryanhcode.sable.physics.config.dimension_physics.DimensionPhysicsData;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class HardPointPush {
    public static final double HARD_POINT_FUEL = 1.0D;
    public static final double HARD_POINT_THRUST = 0.1D;
    private static final double PLAYER_MASS = 100.0D;
    private static final double AIR_DRAG = 0.005D;
    private static final double TICK = 0.05D;
    private static final double TICKS = 20.0D;
    private static final long ALLOWANCE_TICKS = 40L;
    private static final Map<ServerPlayer, Vec3> LAST = new WeakHashMap<>();
    private static final Map<ServerPlayer, double[]> ALLOWANCE = new WeakHashMap<>();
    private static final Map<ServerPlayer, List<ServerSubLevel>> WORN = new WeakHashMap<>();
    private static final Map<ServerPlayer, Kick> KICKS = new WeakHashMap<>();

    private record Kick(Vector3d impulse, double mass) {}

    public static void kick(ServerSubLevel build, Vector3d impulse) {
        ServerSubLevel root = CarriedBuilds.rootHat(build);
        ServerPlayer holder = root == null ? null : CarriedBuilds.holder(root);
        if (holder == null || !impulse.isFinite()) return;
        double scale = root.logicalPose().scale().x();
        build.logicalPose().orientation().transform(impulse).mul(scale * scale * scale);
        KICKS.merge(holder, new Kick(impulse, Hosted.mass(root)),
                (before, next) -> new Kick(next.impulse().add(before.impulse()), Math.max(before.mass(), next.mass())));
    }

    public static double fuelFactor(@Nullable Level level, BlockPos pos) {
        return scaleAt(level, pos) == 1.0D ? 1.0D : HARD_POINT_FUEL;
    }

    public static double thrustFactor(ServerSubLevel subLevel) {
        return scaleOf(subLevel) == 1.0D ? 1.0D : HARD_POINT_THRUST;
    }

    public static double scaleAt(@Nullable Level level, BlockPos pos) {
        if (level == null || level.isClientSide()) return 1.0D;
        return scaleOf(Sable.HELPER.getContaining(level, pos));
    }

    private static double scaleOf(@Nullable SubLevel subLevel) {
        ServerSubLevel root = CarriedBuilds.rootHat(subLevel);
        if (root == null) return 1.0D;
        for (List<ServerSubLevel> worn : WORN.values()) if (worn.contains(root)) return HardPointItem.SCALE;
        BuildHostBlockEntity.Site site = BuildSites.siteOf(root);
        return site != null && site.bone().bodySpot() ? HardPointItem.SCALE : 1.0D;
    }

    public static double playerMass(double playerScale) {
        double scale = playerScale * HardPointItem.SCALE;
        return PLAYER_MASS * scale * scale * scale;
    }

    public static @Nullable ServerPlayer wearerOf(ServerSubLevel hardPoint) {
        for (Map.Entry<ServerPlayer, List<ServerSubLevel>> entry : WORN.entrySet())
            if (!entry.getKey().isRemoved() && entry.getValue().contains(hardPoint)) return entry.getKey();
        return null;
    }

    public static List<ServerSubLevel> hardPoints(ServerPlayer player) {
        return WORN.getOrDefault(player, List.of());
    }

    public static double allowance(ServerPlayer player) {
        double[] allowed = ALLOWANCE.get(player);
        if (allowed == null) return 0.0D;
        if (player.level().getGameTime() - (long) allowed[1] > ALLOWANCE_TICKS) {
            ALLOWANCE.remove(player);
            return 0.0D;
        }
        return allowed[0];
    }

    static void apply(ServerPlayer player, List<ServerSubLevel> hardPoints) {
        Vec3 last = LAST.put(player, player.position());
        if (hardPoints.isEmpty()) WORN.remove(player);
        else WORN.put(player, List.copyOf(hardPoints));
        Kick kick = KICKS.remove(player);
        if (hardPoints.isEmpty() && kick == null || player.isPassenger()) return;
        Vector3d push = kick == null ? new Vector3d() : kick.impulse();
        List<Hosted.Thrust> thrusts = new ArrayList<>();
        Matrix3d drag = new Matrix3d().zero();
        Vector3d aeroLift = new Vector3d();
        double mass = kick == null ? 0.0D : kick.mass();
        for (ServerSubLevel hardPoint : hardPoints) {
            if (!Hosted.isRoot(hardPoint)) continue;
            push.add(Hosted.push(hardPoint));
            thrusts.addAll(Hosted.thrusts(hardPoint));
            Hosted.Aero aero = Hosted.aero(hardPoint);
            drag.add(aero.drag());
            aeroLift.add(aero.lift());
            mass += Hosted.mass(hardPoint);
        }
        boolean still = aeroLift.lengthSquared() == 0.0D && drag.m00() == 0.0D && drag.m11() == 0.0D && drag.m22() == 0.0D;
        boolean aeroActive = !hardPoints.isEmpty() && SuitDynamics.aeroActive(player);
        double playerScale = Pym.entities().scaleOf(player);
        double gravity = player.getAttributeValue(Attributes.GRAVITY);
        double sable = DimensionPhysicsData.getGravity(player.level()).length();
        if (sable <= 0.0D) return;
        double playerMass = playerMass(playerScale);
        double total = playerMass + mass;
        double factor = gravity / (total * sable * TICK);
        Vector3d centre = BodyPoses.centre(player);
        List<HardPointPushPayload.Thrust> sent = new ArrayList<>(thrusts.size());
        for (Hosted.Thrust thrust : thrusts) {
            sent.add(new HardPointPushPayload.Thrust(thrust.impulse().mul(factor), thrust.airflowDirection(), thrust.airflow(),
                    new Vector3d(thrust.position()).sub(centre)));
        }
        double air = factor * TICKS;
        HardPointPushPayload.Spin spin = !hardPoints.isEmpty() && SuitDynamics.active(player)
                ? spin(player, hardPoints, centre, factor, air, total, playerMass / total) : HardPointPushPayload.Spin.none();
        HardPointPushPayload.Aero aero = still ? HardPointPushPayload.Aero.none() : new HardPointPushPayload.Aero(new double[] {
                drag.m00() * air, drag.m10() * air, drag.m20() * air,
                drag.m01() * air, drag.m11() * air, drag.m21() * air,
                drag.m02() * air, drag.m12() * air, drag.m22() * air}, aeroLift.mul(air));
        double airDrag = aeroActive && playerScale > 0.0D ? AIR_DRAG / playerScale : 0.0D;
        HardPointPushPayload payload = new HardPointPushPayload(push.mul(factor), sent, aero, airDrag, spin);
        if (!payload.finite()) return;
        PacketDistributor.sendToPlayer(player, payload);
        Vector3d moved = last == null ? new Vector3d() : new Vector3d(player.getX() - last.x, player.getY() - last.y, player.getZ() - last.z);
        if (!moved.isFinite()) return;
        Vector3d change = payload.applyForces(moved, aeroActive, null).sub(moved);
        double speed = moved.length() + change.length();
        double[] allowed = ALLOWANCE.get(player);
        long now = player.level().getGameTime();
        if (allowed == null || now - (long) allowed[1] > ALLOWANCE_TICKS || speed * speed >= allowed[0]) {
            ALLOWANCE.put(player, new double[] {speed * speed, now});
        }
        double lift = change.y;
        if (lift <= 0.0D) return;
        ((ServerGamePacketListenerAccessor) player.connection).suityourself$setAboveGroundTickCount(0);
        if (last == null || gravity <= 0.0D) return;
        double descent = Math.max(0.0D, -moved.y);
        player.fallDistance = (float) Math.max(0.0D, player.fallDistance - Math.min(1.0D, lift / gravity) * descent);
    }

    private static HardPointPushPayload.Spin spin(ServerPlayer player, List<ServerSubLevel> hardPoints, Vector3d centre,
                                                  double factor, double air, double total, double share) {
        Vector3d torque = new Vector3d();
        Matrix3d drag = new Matrix3d().zero();
        Vector3d lift = new Vector3d();
        Matrix3d spin = new Matrix3d().zero();
        Matrix3d inertia = new Matrix3d().zero();
        for (ServerSubLevel hardPoint : hardPoints) {
            if (!Hosted.isRoot(hardPoint)) continue;
            torque.add(Hosted.torque(hardPoint, centre));
            Hosted.AeroMoment moment = Hosted.aeroMoment(hardPoint, centre);
            drag.add(moment.drag());
            lift.add(moment.lift());
            spin.add(moment.spin());
            inertia.add(Hosted.inertia(hardPoint, centre));
        }
        Quaterniond pose = BodyPoses.get(player);
        Matrix3d world = new Matrix3d().set(pose == null ? BodyPoses.upright(player.yBodyRot) : pose);
        Matrix3d body = new Matrix3d(world).transpose();
        return new HardPointPushPayload.Spin(true, torque.mul(factor),
                new Matrix3d(body).mul(drag).mul(world).scale(air), body.transform(lift).mul(air),
                new Matrix3d(body).mul(spin).mul(world).scale(air),
                new Matrix3d(body).mul(inertia).mul(world).scale(1.0D / total), share);
    }

    private HardPointPush() {}
}
