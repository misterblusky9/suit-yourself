package com.misterblusky9.suityourself.build;

import org.joml.Matrix3d;
import org.joml.Matrix3dc;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.Quaterniondc;

public final class PostureStabilizer {
    public record Target(Quaterniond orientation, double drive) {}
    public static final double RATE = .24, BARE_IMPULSE = .10, PASSIVE_SPIN_DRAG = .10;

    private static Quaterniond yaw(Quaterniondc q) {
        double y = q.y(), w = q.w();
        return y*y + w*w < 1e-12 ? new Quaterniond()
                : new Quaterniond().rotationY(2 * Math.atan2(y, w));
    }

    public static Target mobilityTarget(Quaterniondc current, double support, boolean flying,
                                        double lookYaw, double lookPitch) {
        Quaterniond up = yaw(current);
        if (!flying) return new Target(up, 1);
        Quaterniond flight = BodyPoses.upright(lookYaw).rotateX(Math.toRadians(90 + lookPitch));
        return new Target(flight.slerp(up, Math.max(0, Math.min(1, support))).normalize(), 1);
    }

    public static double composure(double angularSpeed) {
        if (!Double.isFinite(angularSpeed)) return 0;
        double x = Math.max(0, Math.min(1, (angularSpeed - .15) / .40));
        return 1 - .8 * x*x*(3 - 2*x);
    }

    public static Quaterniond recordedTarget(Quaterniondc current, PlayerLimbPoses.Drive torso,
                                             double lookYaw, double lookPitch) {
        Vector3d turn = WearerRig.limbRotation(torso.swing(), torso.raise(), true);
        Quaterniond offset = new Quaterniond().rotationZYX(-turn.z, -turn.y, turn.x);
        return switch (torso.frame()) {
            case GRAVITY -> yaw(new Quaterniond(current).mul(new Quaterniond(offset).conjugate()))
                    .mul(offset).normalize();
            case LOOK_VECTOR -> BodyPoses.upright(lookYaw).rotateX(Math.toRadians(90 + lookPitch));
            case UPRIGHT -> yaw(current);
            case HORIZONTAL -> BodyPoses.upright(lookYaw).rotateX(Math.PI / 2);
            case NATURAL -> mobilityTarget(current, 0, false, lookYaw, lookPitch).orientation();
            case DAMPENED, DISABLED -> new Quaterniond(current);
        };
    }

    public static Vector3d impulse(Quaterniondc current, Quaterniondc target, double drive,
                                  Matrix3dc inertia, Vector3dc omega, double rate, double limit) {
        if (!(limit > 0) || !Double.isFinite(limit)) return new Vector3d();
        Quaterniond error = new Quaterniond(target).mul(new Quaterniond(current).conjugate()).normalize();
        if (error.w < 0) error.set(-error.x, -error.y, -error.z, -error.w);
        Vector3d axis = new Vector3d(error.x, error.y, error.z);
        double sin = axis.length();
        Vector3d desired = sin < 1.0E-9 ? new Vector3d()
                : axis.mul(Math.min(.22, 2 * Math.atan2(sin, error.w) * rate) * drive / sin);
        Vector3d impulse = new Matrix3d(inertia).transform(desired.sub(omega));
        if (!impulse.isFinite()) return new Vector3d();
        double length = impulse.length();
        if (length > limit) impulse.mul(limit / length);
        return impulse;
    }

    public static Vector3d sharedImpulse(Quaterniondc current, Target natural, Quaterniondc recorded,
                                        Matrix3dc inertia, Vector3dc omega, double rate, double bareLimit,
                                        SuitDynamics.GyroBudget budget) {
        if (!(budget.available() > 0)) return new Vector3d();
        bareLimit *= composure(omega.length());
        Vector3d result = new Vector3d();
        double naturalWeight = 1 - budget.claimed(), drivenWeight = budget.claimed();
        if (budget.natural() > 0 && naturalWeight > 0) result.add(impulse(current, natural.orientation(), natural.drive(),
                inertia, omega, rate, bareLimit * budget.natural() / naturalWeight).mul(naturalWeight));
        if (budget.driven() > 0 && drivenWeight > 0) result.add(impulse(current, recorded, 1,
                inertia, omega, rate, bareLimit * budget.driven() / drivenWeight).mul(drivenWeight));
        return result;
    }

    private PostureStabilizer() {}
}
