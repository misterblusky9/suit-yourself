package com.misterblusky9.suityourself.build;

import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import net.minecraft.nbt.CompoundTag;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;

public record BuildGlide(Vector3d pivot, Vector3d reach, Quaterniond turn, long tick) {
    public static final String KEY = "glide";
    public static final double TICKS = 10.0D;
    private static final double CURVE = 5.0D;

    public static BuildGlide between(Pose3dc frame, Pose3dc before, Pose3dc after, Vector3dc anchor, long tick) {
        Vector3d pivot = frame.transformPositionInverse(after.transformPosition(new Vector3d(anchor)));
        Vector3d reach = frame.transformPositionInverse(before.transformPosition(new Vector3d(anchor))).sub(pivot);
        Quaterniond inverse = new Quaterniond(frame.orientation()).conjugate();
        Quaterniond from = new Quaterniond(inverse).mul(before.orientation());
        Quaterniond to = new Quaterniond(inverse).mul(after.orientation());
        return new BuildGlide(pivot, reach, from.mul(to.conjugate()).normalize(), tick);
    }

    public boolean runs(long now) {
        return now >= tick && now - tick < TICKS;
    }

    public Pose3d at(Pose3d settled, double age) {
        if (age >= TICKS) return settled;
        double progress = Math.pow(Math.max(age, 0.0D) / TICKS, CURVE);
        Quaterniond rotation = new Quaterniond(turn).slerp(new Quaterniond(), Math.min(progress * 2.0D, 1.0D));
        Pose3d pose = new Pose3d(settled);
        rotation.transform(pose.position().sub(pivot)).add(pivot).fma(1.0D - progress, reach);
        pose.orientation().premul(rotation).normalize();
        return pose;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putDouble("px", pivot.x);
        tag.putDouble("py", pivot.y);
        tag.putDouble("pz", pivot.z);
        tag.putDouble("rx", reach.x);
        tag.putDouble("ry", reach.y);
        tag.putDouble("rz", reach.z);
        tag.putDouble("qx", turn.x);
        tag.putDouble("qy", turn.y);
        tag.putDouble("qz", turn.z);
        tag.putDouble("qw", turn.w);
        tag.putLong("tick", tick);
        return tag;
    }

    public static BuildGlide load(CompoundTag tag) {
        return new BuildGlide(new Vector3d(tag.getDouble("px"), tag.getDouble("py"), tag.getDouble("pz")),
                new Vector3d(tag.getDouble("rx"), tag.getDouble("ry"), tag.getDouble("rz")),
                new Quaterniond(tag.getDouble("qx"), tag.getDouble("qy"), tag.getDouble("qz"), tag.getDouble("qw")),
                tag.getLong("tick"));
    }
}
