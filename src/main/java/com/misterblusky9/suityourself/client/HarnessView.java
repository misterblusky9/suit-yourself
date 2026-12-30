package com.misterblusky9.suityourself.client;

import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

public final class HarnessView {
    private static final double ALIGN_RATE = 10.0D;
    private static final double LEVEL_RATE = 8.0D;
    private static final double LEVELLED = Math.toRadians(0.1D);
    private static final double NEAR_LOOK = 0.5D;
    private static final double TWIST_EASE = 0.15D;

    private final Quaterniond frame = new Quaterniond();
    private final Vector3d plumb = new Vector3d(0.0D, 1.0D, 0.0D);
    private @Nullable Quaterniond body;
    private double twist;
    private double yaw;
    private double pitch;
    private long seen = System.nanoTime();

    public HarnessView(double yaw, double pitch) {
        this.yaw = yaw;
        this.pitch = pitch;
        frame.set(frame(yaw, pitch, 0.0D));
    }

    public double yaw() {
        return yaw;
    }

    public double pitch() {
        return pitch;
    }

    public double roll() {
        Quaterniond level = frame(yaw, pitch, 0.0D);
        Vector3d up = up();
        return Math.toDegrees(Math.atan2(up.dot(level.transform(new Vector3d(1.0D, 0.0D, 0.0D))),
                up.dot(level.transform(new Vector3d(0.0D, 1.0D, 0.0D)))));
    }

    public double elapsed(long nanos) {
        double seconds = (nanos - seen) * 1.0E-9D;
        seen = nanos;
        return seconds;
    }

    public Vector3d look() {
        return frame.transform(new Vector3d(0.0D, 0.0D, -1.0D));
    }

    public Vector3d up() {
        return frame.transform(new Vector3d(0.0D, 1.0D, 0.0D));
    }

    public void accept(double newYaw, double newPitch) {
        if ((float) newYaw == (float) yaw && (float) newPitch == (float) pitch) return;
        double roll = roll();
        Vector3d from = look();
        Vector3d to = frame(newYaw, newPitch, 0.0D).transform(new Vector3d(0.0D, 0.0D, -1.0D));
        if (from.dot(to) > NEAR_LOOK) frame.premul(new Quaterniond().rotationTo(from, to)).normalize();
        else frame.set(frame(newYaw, newPitch, roll));
        yaw = newYaw;
        pitch = newPitch;
    }

    public void turn(double yawDegrees, double pitchDegrees, double contact) {
        Vector3d up = up();
        Vector3d axis = new Vector3d(up);
        double upright = plumb.lengthSquared();
        if (contact > 0 && upright > 1.0E-6D) {
            Vector3d look = look();
            Vector3d steady = new Vector3d(plumb).normalize();
            if (steady.dot(up) < 0.0D) steady.negate();
            axis.mul(steady.dot(up)).fma(steady.dot(look), look).lerp(up, 1.0D - upright * contact);
        }
        double angle = -Math.toRadians(yawDegrees) * axis.length();
        if (Math.abs(angle) > 1.0E-12D) {
            axis.normalize();
            frame.premul(new Quaterniond().fromAxisAngleRad(axis.x, axis.y, axis.z, angle));
        }
        frame.rotateX(-Math.toRadians(pitchDegrees)).normalize();
        Vector3d look = look();
        double flat = Math.sqrt(look.x * look.x + look.z * look.z);
        pitch = Math.toDegrees(Math.atan2(-look.y, flat));
        if (flat > 1.0E-9D) yaw += wrap(Math.toDegrees(Math.atan2(-look.x, look.z)) - yaw);
    }

    public void follow(Quaterniondc orientation, double seconds) {
        Vector3d look = look();
        if (body != null) {
            Quaterniond change = new Quaterniond(orientation).mul(new Quaterniond(body).conjugate());
            double along = change.x * look.x + change.y * look.y + change.z * look.z;
            twist += 2.0D * Math.atan2(change.w < 0.0D ? -along : along, Math.abs(change.w));
            double eased = twist * (1.0D - Math.exp(-seconds / TWIST_EASE));
            bank(look, eased);
            twist -= eased;
        }
        body = new Quaterniond(orientation);
        Vector3d right = orientation.transform(new Vector3d(1.0D, 0.0D, 0.0D));
        plumb.set(0.0D, 1.0D, 0.0D).fma(-right.y, right);
        Vector3d up = up();
        Vector3d target = new Vector3d(plumb).fma(-plumb.dot(look), look);
        if (target.dot(up) < 0.0D) target.negate();
        double weight = target.lengthSquared();
        if (weight < 1.0E-6D) return;
        double error = Math.atan2(look.dot(new Vector3d(up).cross(target)), up.dot(target));
        bank(look, error * (1.0D - Math.exp(-ALIGN_RATE * weight * seconds)));
    }

    public boolean level(double seconds) {
        body = null;
        twist = 0.0D;
        plumb.set(0.0D, 1.0D, 0.0D);
        double roll = roll() * Math.exp(-LEVEL_RATE * seconds);
        boolean levelled = Math.abs(Math.toRadians(roll)) < LEVELLED;
        frame.set(frame(yaw, pitch, levelled ? 0.0D : roll));
        return levelled;
    }

    private void bank(Vector3d look, double angle) {
        frame.premul(new Quaterniond().fromAxisAngleRad(look.x, look.y, look.z, angle)).normalize();
    }

    private static Quaterniond frame(double yaw, double pitch, double roll) {
        return new Quaterniond().rotationYXZ(Math.PI - Math.toRadians(yaw), -Math.toRadians(pitch), -Math.toRadians(roll));
    }

    private static double wrap(double degrees) {
        double turned = degrees % 360.0D;
        if (turned >= 180.0D) turned -= 360.0D;
        if (turned < -180.0D) turned += 360.0D;
        return turned;
    }
}
