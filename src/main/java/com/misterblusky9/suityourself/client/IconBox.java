package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.api.client.SuitClientExtension;
import dev.ryanhcode.sable.companion.math.BoundingBox3ic;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class IconBox {
    private static final long SHRINK_TICKS = 200;
    private static final Map<UUID, IconBox> ALL = new HashMap<>();

    private record Rest(BlockPos root, BlockPos part, Pose3d pose) {}

    private final Map<UUID, Rest> rests = new HashMap<>();
    private double @Nullable [] shown;
    private double @Nullable [] pending;
    private long since;

    public static double @Nullable [] of(@Nullable UUID token, ClientSubLevel mirror) {
        BoundingBox3ic bounds = mirror.getPlot().getBoundingBox();
        if (bounds == null) return null;
        double[] box = box(bounds);
        if (token == null || Minecraft.getInstance().level == null) return box;
        IconBox icon = ALL.computeIfAbsent(token, ignored -> new IconBox());
        BlockPos centre = mirror.getPlot().getCenterBlock();
        contraptions(token, mirror, null, box);
        Set<UUID> present = new HashSet<>();
        for (BuildMirrors.Rider rider : BuildMirrors.riders(token)) {
            present.add(rider.mirror().getUniqueId());
            ClientSubLevel part = rider.mirror();
            BoundingBox3ic inside = part.getPlot().getBoundingBox();
            if (part.isRemoved() || inside == null) continue;
            Pose3d pose = icon.rest(part.getUniqueId(), centre, part.getPlot().getCenterBlock(), rider.relative());
            include(box, pose, box(inside));
            contraptions(token, part, pose, box);
        }
        icon.rests.keySet().retainAll(present);
        double[] local = shifted(box, centre, -1.0);
        return shifted(icon.settle(local, Minecraft.getInstance().level.getGameTime()), centre, 1.0);
    }

    private static void contraptions(UUID token, ClientSubLevel part, @Nullable Pose3dc pose, double[] box) {
        SuitClientExtension.each(extension -> extension.extents(token, part, extent -> include(box, pose, box(extent))));
    }

    private Pose3d rest(UUID part, BlockPos root, BlockPos plot, Pose3dc pose) {
        Rest rest = rests.get(part);
        if (rest == null || !rest.root().equals(root) || !rest.part().equals(plot)) {
            rest = new Rest(root, plot, new Pose3d(pose));
            rests.put(part, rest);
        }
        return rest.pose();
    }

    public double[] settle(double[] now, long tick) {
        if (shown == null) return shown = now;
        double[] grown = shown.clone();
        include(grown, null, now);
        if (!Arrays.equals(grown, shown)) {
            shown = grown;
            pending = null;
        }
        if (Arrays.equals(now, shown)) {
            pending = null;
        } else if (pending == null || tick < since) {
            pending = now;
            since = tick;
        } else {
            include(pending, null, now);
            if (tick - since >= SHRINK_TICKS) {
                shown = pending;
                pending = null;
            }
        }
        return shown;
    }

    public static void include(double[] box, @Nullable Pose3dc pose, double[] added) {
        for (int corner = 0; corner < 8; corner++) {
            Vector3d point = new Vector3d(added[(corner & 1) == 0 ? 0 : 3], added[(corner & 2) == 0 ? 1 : 4],
                    added[(corner & 4) == 0 ? 2 : 5]);
            if (pose != null) pose.transformPosition(point);
            for (int axis = 0; axis < 3; axis++) {
                box[axis] = Math.min(box[axis], point.get(axis));
                box[axis + 3] = Math.max(box[axis + 3], point.get(axis));
            }
        }
    }

    private static double[] shifted(double[] box, BlockPos by, double sign) {
        return new double[] {box[0] + by.getX() * sign, box[1] + by.getY() * sign, box[2] + by.getZ() * sign,
                box[3] + by.getX() * sign, box[4] + by.getY() * sign, box[5] + by.getZ() * sign};
    }

    private static double[] box(BoundingBox3ic bounds) {
        return new double[] {bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX() + 1, bounds.maxY() + 1, bounds.maxZ() + 1};
    }

    private static double[] box(AABB bounds) {
        return new double[] {bounds.minX, bounds.minY, bounds.minZ, bounds.maxX, bounds.maxY, bounds.maxZ};
    }

    static void forget(UUID token) {
        ALL.remove(token);
    }

    static void clear() {
        ALL.clear();
    }
}
