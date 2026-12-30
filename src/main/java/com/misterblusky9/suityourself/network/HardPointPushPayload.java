package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.SuitYourself;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.List;

public record HardPointPushPayload(Vector3d push, List<Thrust> thrusts, Aero aero, double airDrag, Spin spin) implements CustomPacketPayload {
    public static final Type<HardPointPushPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "hard_point_push"));

    public static final StreamCodec<FriendlyByteBuf, HardPointPushPayload> STREAM_CODEC =
            StreamCodec.of(HardPointPushPayload::write, HardPointPushPayload::read);

    public static final double MAX_CHANGE = 1.0D;
    public static final double AIRFLOW_SCALE = 2.0D;
    public static final double AIRFLOW_KNEE = 0.9D;

    public boolean finite() {
        if (!push.isFinite() || !aero.finite() || !Double.isFinite(airDrag) || airDrag < 0.0D || !spin.finite()) return false;
        for (Thrust thrust : thrusts) {
            if (!thrust.push().isFinite() || !thrust.airflowDirection().isFinite() || !Double.isFinite(thrust.airflow())
                    || !thrust.arm().isFinite()) return false;
        }
        return true;
    }

    public Vector3d apply(Vector3dc velocity, boolean gliding) {
        return apply(velocity, gliding, null);
    }

    public Vector3d apply(Vector3dc velocity, boolean gliding, double[] fractions) {
        return applyForces(velocity, true, fractions);
    }

    public Vector3d apply(Vector3dc velocity, boolean gliding, boolean aeroActive, double[] fractions) {
        return applyForces(velocity, aeroActive, fractions);
    }

    public Vector3d applyForces(Vector3dc velocity, boolean aeroActive, double[] fractions) {
        Vector3d result = new Vector3d(velocity).add(push);
        for (int i = 0; i < thrusts.size(); i++) {
            Thrust thrust = thrusts.get(i);
            double fraction = thrust.fraction(result, AIRFLOW_SCALE, AIRFLOW_KNEE);
            if (fractions != null) fractions[i] = fraction;
            result.fma(fraction, thrust.push());
        }
        if (aeroActive) aero.solve(result);
        Vector3d change = result.sub(velocity);
        if (!change.isFinite()) return new Vector3d(velocity);
        double size = change.length();
        if (size > MAX_CHANGE) change.mul(MAX_CHANGE / size);
        Vector3d moved = change.add(velocity);
        if (airDrag > 0.0D) moved.div(1.0D + airDrag * moved.length());
        return moved;
    }

    private static void write(FriendlyByteBuf buf, HardPointPushPayload payload) {
        writeVector(buf, payload.push);
        buf.writeVarInt(payload.thrusts.size());
        for (Thrust thrust : payload.thrusts) {
            writeVector(buf, thrust.push());
            writeVector(buf, thrust.airflowDirection());
            buf.writeDouble(thrust.airflow());
            writeVector(buf, thrust.arm());
        }
        for (double value : payload.aero.drag()) buf.writeDouble(value);
        writeVector(buf, payload.aero.lift());
        buf.writeDouble(payload.airDrag);
        buf.writeBoolean(payload.spin.present());
        if (!payload.spin.present()) return;
        writeVector(buf, payload.spin.torque());
        writeMatrix(buf, payload.spin.drag());
        writeVector(buf, payload.spin.lift());
        writeMatrix(buf, payload.spin.spin());
        writeMatrix(buf, payload.spin.inertia());
        buf.writeDouble(payload.spin.share());
    }

    private static void writeMatrix(FriendlyByteBuf buf, Matrix3d matrix) {
        for (double value : matrix.get(new double[9])) buf.writeDouble(value);
    }

    private static Matrix3d readMatrix(FriendlyByteBuf buf) {
        double[] values = new double[9];
        for (int i = 0; i < 9; i++) values[i] = buf.readDouble();
        return new Matrix3d().set(values);
    }

    private static HardPointPushPayload read(FriendlyByteBuf buf) {
        Vector3d push = readVector(buf);
        int count = buf.readVarInt();
        List<Thrust> thrusts = new ArrayList<>(count);
        for (int i = 0; i < count; i++) thrusts.add(new Thrust(readVector(buf), readVector(buf), buf.readDouble(), readVector(buf)));
        double[] drag = new double[9];
        for (int i = 0; i < 9; i++) drag[i] = buf.readDouble();
        Aero aero = new Aero(drag, readVector(buf));
        double airDrag = buf.readDouble();
        Spin spin = buf.readBoolean()
                ? new Spin(true, readVector(buf), readMatrix(buf), readVector(buf), readMatrix(buf), readMatrix(buf), buf.readDouble())
                : Spin.none();
        return new HardPointPushPayload(push, thrusts, aero, airDrag, spin);
    }

    private static void writeVector(FriendlyByteBuf buf, Vector3dc vector) {
        buf.writeDouble(vector.x());
        buf.writeDouble(vector.y());
        buf.writeDouble(vector.z());
    }

    private static Vector3d readVector(FriendlyByteBuf buf) {
        return new Vector3d(buf.readDouble(), buf.readDouble(), buf.readDouble());
    }

    @Override
    public Type<HardPointPushPayload> type() {
        return TYPE;
    }

    public record Spin(boolean present, Vector3d torque, Matrix3d drag, Vector3d lift, Matrix3d spin, Matrix3d inertia,
                       double share) {
        public static Spin none() {
            return new Spin(false, new Vector3d(), new Matrix3d().zero(), new Vector3d(), new Matrix3d().zero(),
                    new Matrix3d().zero(), 1.0D);
        }

        public boolean finite() {
            return torque.isFinite() && drag.isFinite() && lift.isFinite() && spin.isFinite() && inertia.isFinite()
                    && Double.isFinite(share) && share > 0.0D && share <= 1.0D;
        }
    }

    public record Thrust(Vector3d push, Vector3d airflowDirection, double airflow, Vector3d arm) {
        private static final double TICKS = 20.0D;

        public double fraction(Vector3dc velocity, double airflowScale, double knee) {
            double airflow = this.airflow * airflowScale;
            if (Math.abs(airflow) <= 0.001D) return 1.0D;
            double start = 1.0D + TICKS * velocity.dot(airflowDirection) / airflow;
            if (start <= 0.0D) return 0.0D;
            double slope = -TICKS * push.dot(airflowDirection) / airflow;
            double band = 1.0D - knee;
            if (slope <= 0.0D) return Math.min(1.0D, start / band);
            return Math.min(1.0D, start / (band + slope));
        }
    }

    public record Aero(double[] drag, Vector3d lift) {
        public static Aero none() {
            return new Aero(new double[9], new Vector3d());
        }

        public boolean isEmpty() {
            if (lift.lengthSquared() != 0.0D) return false;
            for (double value : drag) if (value != 0.0D) return false;
            return true;
        }

        public boolean finite() {
            if (drag.length != 9 || !lift.isFinite()) return false;
            for (double value : drag) if (!Double.isFinite(value)) return false;
            return true;
        }

        public void solve(Vector3d velocity) {
            if (isEmpty()) return;
            double speed = velocity.length();
            double ux = 0.0D, uy = 0.0D, uz = 0.0D;
            if (speed > 1.0E-9D) {
                ux = velocity.x / speed;
                uy = velocity.y / speed;
                uz = velocity.z / speed;
            }
            double a = 1.0D + drag[0] + lift.x * ux, b = drag[1] + lift.x * uy, c = drag[2] + lift.x * uz;
            double d = drag[3] + lift.y * ux, e = 1.0D + drag[4] + lift.y * uy, f = drag[5] + lift.y * uz;
            double g = drag[6] + lift.z * ux, h = drag[7] + lift.z * uy, i = 1.0D + drag[8] + lift.z * uz;
            double ei = e * i - f * h, fg = f * g - d * i, dh = d * h - e * g;
            double det = a * ei + b * fg + c * dh;
            if (Double.isFinite(det) && det > 1.0E-9D) {
                double x = velocity.x, y = velocity.y, z = velocity.z;
                Vector3d solved = new Vector3d(
                        (ei * x + (c * h - b * i) * y + (b * f - c * e) * z) / det,
                        (fg * x + (a * i - c * g) * y + (c * d - a * f) * z) / det,
                        (dh * x + (b * g - a * h) * y + (a * e - b * d) * z) / det);
                if (solved.isFinite()) {
                    velocity.set(solved);
                    return;
                }
            }
            double x = velocity.x, y = velocity.y, z = velocity.z;
            velocity.sub(
                    drag[0] * x + drag[1] * y + drag[2] * z + speed * lift.x,
                    drag[3] * x + drag[4] * y + drag[5] * z + speed * lift.y,
                    drag[6] * x + drag[7] * y + drag[8] * z + speed * lift.z);
        }
    }
}
