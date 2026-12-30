package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.FlightHarnessItem;
import com.misterblusky9.suityourself.item.PhysicsHarnessItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

public final class SuitDynamics {
    public static final int JUMP_TICKS = 12;

    public static boolean active(LivingEntity entity) {
        if (!(entity instanceof Player player)) return false;
        return FlightHarnessItem.worn(player) || PhysicsHarnessItem.worn(player) || hasBuiltArmor(player);
    }

    public static boolean hasBuiltArmor(Player player) {
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var stack = player.getItemBySlot(slot);
            for (Bone bone : Pieces.built(stack)) if (bone.spot()) return true;
        }
        return false;
    }

    public static boolean eligible(Player player) {
        return player.isAlive() && !player.isPassenger() && !player.getAbilities().flying
                && !player.isInWater() && !player.isInLava() && !player.onClimbable()
                && !player.isSleeping() && !player.isAutoSpinAttack() && !player.isSpectator();
    }

    public static boolean aeroActive(Player player) {
        return active(player) ? eligible(player) : player.isFallFlying();
    }

    public static Vec3 limitAirInput(Vec3 before, Vec3 after, double ordinary) {
        double limit = Math.max(before.horizontalDistance(), ordinary);
        double speed = after.horizontalDistance();
        if (speed <= limit) return after;
        return new Vec3(after.x * limit / speed, after.y, after.z * limit / speed);
    }

    public static double support(double previous, boolean grounded) {
        double target = grounded ? 1.0 : 0.0;
        return previous + Math.max(-0.25, Math.min(0.25, target - previous));
    }

    public static double steadiness(double previous, int airTicks) {
        return support(previous, airTicks <= JUMP_TICKS);
    }

    public static double locomotion(double support, double airAuthority) {
        return support + (1.0 - support) * airAuthority;
    }

    public static double gyro(double bodyShare, double torsoLock) {
        double load = Math.max(0, Math.min(1, bodyShare));
        return load * (1 - Math.max(0, Math.min(1, torsoLock)));
    }

    public record GyroBudget(double available, double natural, double driven, double claimed) {}

    public static GyroBudget gyroBudget(double bodyShare, PlayerLimbPoses.Snapshot state) {
        double share = Math.max(0, Math.min(1, bodyShare));
        double balance = 1 - .03 * (state.authority(PlayerLimbPoses.RIGHT_ARM) + state.authority(PlayerLimbPoses.LEFT_ARM))
                - .09 * (state.authority(PlayerLimbPoses.RIGHT_LEG) + state.authority(PlayerLimbPoses.LEFT_LEG));
        double capacity = gyro(share, 0) * balance;
        var torso = state.part(PlayerLimbPoses.TORSO);
        double claimed = torso == null || torso.frame().usesNatural() ? 0 : Math.max(0, Math.min(1, torso.authority()));
        double n = capacity * (1 - claimed);
        double d = torso == null || torso.frame() == PlayerLimbPoses.TorsoFrame.DISABLED ? 0 : capacity * claimed;
        return new GyroBudget(n + d, n, d, claimed);
    }

    public static float ramp(float previous, float target, int ticks) {
        if (ticks <= 0) return target;
        float step = 1.0F / ticks;
        if (Math.abs(target - previous) <= step + 1e-6F) return target;
        return previous + Math.copySign(step, target - previous);
    }

    public static boolean upright(org.joml.Quaterniondc pose, double degrees) {
        return pose == null || BodyPoses.head(pose).y >= Math.cos(Math.toRadians(degrees));
    }

    public static boolean landingReady(boolean grounded, double support, org.joml.Quaterniondc pose, double spin,
                                       PlayerLimbPoses.Drive torso, boolean manualPosture) {
        if (!grounded || support < .75 || !upright(pose, 10) || (!Double.isFinite(spin) || spin > .10) || manualPosture) return false;
        if (torso == null || torso.frame().allowsGroundRelease()) return true;
        return torso.frame() == PlayerLimbPoses.TorsoFrame.GRAVITY
                && upright(PostureStabilizer.recordedTarget(new Quaterniond(), torso, 0, 0), 5);
    }

    public static double gyro(double bodyShare, PlayerLimbPoses.Snapshot state) {
        return gyroBudget(bodyShare, state).natural();
    }

    public static Matrix3d bodyInertia(Player player, double share) {
        double scale = BodyPoses.scale(player);
        Matrix3d result = new Matrix3d().zero();
        var state = PlayerLimbPoses.get(player);
        segment(result, share * .08, scale, .47, .47, .47, new Vector3d(0,.65,0), new Vector3d(), new Quaterniond());
        segment(result, share * .44, scale, .47, .70, .24, new Vector3d(0,.21,0), new Vector3d(), new Quaterniond());
        limb(result, state, PlayerLimbPoses.RIGHT_ARM, true, share * .06, scale, -.35, .43, .70);
        limb(result, state, PlayerLimbPoses.LEFT_ARM, false, share * .06, scale, .35, .43, .70);
        limb(result, state, PlayerLimbPoses.RIGHT_LEG, true, share * .18, scale, -.12, -.15, .70);
        limb(result, state, PlayerLimbPoses.LEFT_LEG, false, share * .18, scale, .12, -.15, .70);
        return result;
    }

    private static void limb(Matrix3d sum, PlayerLimbPoses.Snapshot state, int part, boolean right,
                             double mass, double scale, double x, double y, double length) {
        var drive = state.part(part);
        Vector3d angle = drive == null ? new Vector3d() : drive.blend(0, 0, 0, right);
        Quaterniond rotation = new Quaterniond().rotationZYX(-angle.z, -angle.y, angle.x);
        segment(sum, mass, scale, .235, length, .235, new Vector3d(x,y,0),
                new Vector3d(0,-length/2,0), rotation);
    }

    private static void segment(Matrix3d sum, double mass, double scale, double w, double h, double d,
                                Vector3d pivot, Vector3d offset, Quaterniond orientation) {
        double m = mass * scale * scale;
        Matrix3d local = new Matrix3d().scaling(m*(h*h+d*d)/12, m*(w*w+d*d)/12, m*(w*w+h*h)/12);
        Matrix3d rot = new Matrix3d().set(orientation);
        sum.add(new Matrix3d(rot).mul(local).mul(rot.transpose()));
        Vector3d r = orientation.transform(offset).add(pivot).mul(scale);
        double x=r.x, y=r.y, z=r.z;
        sum.add(new Matrix3d().set(new double[]{mass*(y*y+z*z),-mass*x*y,-mass*x*z,
                -mass*x*y,mass*(x*x+z*z),-mass*y*z,-mass*x*z,-mass*y*z,mass*(x*x+y*y)}));
    }
    private SuitDynamics() {}
}
