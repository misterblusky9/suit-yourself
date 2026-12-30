package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.pym.api.client.Mirrors;
import com.misterblusky9.suityourself.client.BuildMirrors;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.mixinterface.clip_overwrite.LevelPoseProviderExtension;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramEntity;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.function.Predicate;

public final class HardPointDiagramPick {
    public static @Nullable EntityHitResult pick(Entity source, Vec3 start, Vec3 end, Predicate<Entity> filter,
                                                 double maxDistanceSquared, @Nullable EntityHitResult found) {
        double best = found == null ? maxDistanceSquared : start.distanceToSqr(found.getLocation());
        EntityHitResult result = found;
        for (ClientSubLevel mirror : BuildMirrors.openParts()) {
            if (BuildMirrors.wearerOf(mirror) == source) continue;
            Pose3dc pose = source.level() instanceof LevelPoseProviderExtension poses
                    ? poses.sable$getPose(mirror) : mirror.logicalPose();
            Vec3 localStart = pose.transformPositionInverse(start);
            Vec3 localEnd = pose.transformPositionInverse(end);
            for (Entity entity : Mirrors.entities(mirror)) {
                if (!(entity instanceof DiagramEntity) || !filter.test(entity)) continue;
                Optional<Vec3> hit = entity.getBoundingBox().inflate(entity.getPickRadius()).clip(localStart, localEnd);
                if (hit.isEmpty()) continue;
                Vec3 world = pose.transformPosition(hit.get());
                double distance = start.distanceToSqr(world);
                if (distance < best) {
                    best = distance;
                    result = new EntityHitResult(entity, world);
                }
            }
        }
        return result;
    }

    private HardPointDiagramPick() {}
}
