package com.misterblusky9.suityourself.compat.propulsion;

import dev.propulsionteam.propulsionsimulated.content.thruster.AbstractThrusterBlockEntity;
import dev.propulsionteam.propulsionsimulated.content.thruster.ThrusterPlumeResolver;
import dev.propulsionteam.propulsionsimulated.content.thruster.ThrusterPlumeSpec;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Objects;

public final class ShaderPlumeGroups {
    private static final int MAX_ENGINES = 64;
    private static final double MAX_SCALE = 0.25;
    private static final double ALIGNMENT = 0.999;

    private ShaderPlumeGroups() {}

    public record Group(boolean leader, int count, Vec3 offset, double spread) {}

    public static Group find(AbstractThrusterBlockEntity source, float partialTicks, Vec3 exhaust) {
        Level level = source.getLevel();
        if (level == null || source.width != 1 || source.isRemoved()) return null;
        if (!(Sable.HELPER.getContaining(level, source.getBlockPos()) instanceof ClientSubLevel part)) return null;
        var scale = part.renderPose().scale();
        if (Math.max(Math.abs(scale.x()), Math.max(Math.abs(scale.y()), Math.abs(scale.z()))) > MAX_SCALE) return null;

        Vec3 axis = exhaust.normalize();
        Direction facing = Direction.getNearest(axis.x, axis.y, axis.z);
        if (axis.dot(Vec3.atLowerCornerOf(facing.getNormal())) < ALIGNMENT) return null;
        ThrusterPlumeSpec spec = ThrusterPlumeResolver.resolve(source);
        if (!spec.active() || spec.power() <= 0.004f) return null;

        var queue = new ArrayDeque<AbstractThrusterBlockEntity>();
        var visited = new HashSet<BlockPos>();
        var engines = new ArrayList<AbstractThrusterBlockEntity>();
        queue.add(source);
        visited.add(source.getBlockPos());
        while (!queue.isEmpty()) {
            var current = queue.removeFirst();
            engines.add(current);
            if (engines.size() > MAX_ENGINES) return null;
            for (Direction side : Direction.values()) {
                if (side.getAxis() == facing.getAxis()) continue;
                BlockPos pos = current.getBlockPos().relative(side);
                if (!visited.add(pos) || !level.hasChunkAt(pos)) continue;
                if (Sable.HELPER.getContaining(level, pos) != part) continue;
                if (!(level.getBlockEntity(pos) instanceof AbstractThrusterBlockEntity other)) continue;
                if (other.isRemoved() || other.width != 1 || other.getType() != source.getType()) continue;
                if (!Objects.equals(other.getDyeColor(), source.getDyeColor())) continue;
                var otherSpec = ThrusterPlumeResolver.resolve(other);
                if (!otherSpec.active() || otherSpec.power() <= 0.004f || otherSpec.style() != spec.style()) continue;
                Vec3 otherAxis = other.getRenderExhaustDirectionLocal(partialTicks).normalize();
                if (otherAxis.dot(Vec3.atLowerCornerOf(facing.getNormal())) < ALIGNMENT) continue;
                queue.add(other);
            }
        }
        if (engines.size() < 2) return null;

        engines.sort((a, b) -> Long.compare(a.getBlockPos().asLong(), b.getBlockPos().asLong()));
        Vec3 origin = source.getRenderNozzlePositionLocal(partialTicks);
        Vec3 offset = Vec3.ZERO;
        double total = 0.0;
        for (var engine : engines) {
            double weight = Math.max(0.001, engine.getCurrentThrust());
            offset = offset.add(engine.getRenderNozzlePositionLocal(partialTicks).subtract(origin).scale(weight));
            total += weight;
        }
        offset = offset.scale(1.0 / total);
        Vec3 center = origin.add(offset);
        double spread = 0.0;
        for (var engine : engines) {
            Vec3 delta = engine.getRenderNozzlePositionLocal(partialTicks).subtract(center);
            spread = Math.max(spread, delta.subtract(axis.scale(delta.dot(axis))).length());
        }
        return new Group(engines.getFirst() == source, engines.size(), offset, spread);
    }
}
