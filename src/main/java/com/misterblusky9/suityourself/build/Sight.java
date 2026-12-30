package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.block.ScopeBlock;
import com.misterblusky9.suityourself.item.ModDataComponents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.pym.api.Hosted;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public record Sight(double x, double y, double z, double zoom) {
    private static final double SAME = 1.0E-3;
    private static final double STILL = 0.01;
    private static final double STRAIGHT = 0.98;
    public static final Codec<Sight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.DOUBLE.fieldOf("x").forGetter(Sight::x), Codec.DOUBLE.fieldOf("y").forGetter(Sight::y),
            Codec.DOUBLE.fieldOf("z").forGetter(Sight::z), Codec.DOUBLE.fieldOf("zoom").forGetter(Sight::zoom)).apply(instance, Sight::new));
    public static final StreamCodec<ByteBuf, Sight> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.DOUBLE, Sight::x, ByteBufCodecs.DOUBLE, Sight::y, ByteBufCodecs.DOUBLE, Sight::z,
            ByteBufCodecs.DOUBLE, Sight::zoom, Sight::new);

    public static @Nullable Sight of(ItemStack stack) {
        Handle handle = Handle.of(stack);
        return handle == null || !handle.aimed() || Pieces.lead(stack) == null ? null
                : stack.get(ModDataComponents.SIGHT.get());
    }

    public boolean scoped() {
        return zoom > 1.0;
    }

    public Vector3d at() {
        return new Vector3d(x, y, z);
    }

    static void refresh(ItemStack stack, Bone bone, ServerSubLevel build) {
        Handle handle = Handle.of(stack);
        if (handle == null || !handle.aimed()) return;
        Sight found = find(stack, bone, handle, build);
        Sight known = stack.get(ModDataComponents.SIGHT.get());
        if (Objects.equals(found, known) || found != null && known != null && found.near(known)) return;
        if (found == null) stack.remove(ModDataComponents.SIGHT.get());
        else stack.set(ModDataComponents.SIGHT.get(), found);
    }

    private static @Nullable Sight find(ItemStack stack, Bone bone, Handle handle, ServerSubLevel build) {
        Quaterniond turn = bone.facing().turn().mul(Pieces.turn(stack, bone));
        int[] offset = Pieces.offset(stack, bone);
        Vector3d point = BuildSites.rotationPoint(build, bone, new Vector3d(offset[0], offset[1], offset[2]), stack);
        Vector3d barrel = turn.transformInverse(new Vector3d(0.0, 0.0, -1.0));
        Sight best = null;
        for (ServerSubLevel part : CarriedBuilds.parts(build)) {
            Pose3d relative = part == build ? null : Hosted.isRoot(build) ? Hosted.relative(build, part) : Detached.relative(part);
            if (part != build && relative == null) continue;
            Vector3d along = relative == null ? barrel : relative.orientation().transformInverse(new Vector3d(barrel));
            Direction ahead = Direction.getNearest(along.x, along.y, along.z);
            if (ahead.getAxis().isVertical()
                    || along.dot(ahead.getStepX(), ahead.getStepY(), ahead.getStepZ()) < STRAIGHT) continue;
            for (Found found : scopes(part, ahead)) {
                Vector3d at = found.eye();
                if (relative != null) relative.transformPosition(at);
                turn.transform(at.sub(point)).mul(handle.size(bone)).add(handle.mount(bone));
                if (best != null && !before(at, best)) continue;
                best = new Sight(rounded(at.x), rounded(at.y), rounded(at.z), found.zoom());
            }
        }
        return best;
    }

    private record Found(Vector3d eye, double zoom) {}

    private static List<Found> scopes(ServerSubLevel part, Direction ahead) {
        List<Found> found = new ArrayList<>();
        for (var holder : part.getPlot().getLoadedChunks()) {
            var chunk = holder.getChunk();
            for (int index = 0; index < chunk.getSectionsCount(); index++) {
                var section = chunk.getSection(index);
                if (section.hasOnlyAir() || !section.maybeHas(state -> state.getBlock() instanceof ScopeBlock)) continue;
                BlockPos corner = new BlockPos(chunk.getPos().getMinBlockX(),
                        chunk.getSectionYFromSectionIndex(index) << 4, chunk.getPos().getMinBlockZ());
                for (int cell = 0; cell < 4096; cell++) {
                    int x = cell & 15;
                    int y = cell >> 8;
                    int z = cell >> 4 & 15;
                    BlockState state = section.getBlockState(x, y, z);
                    if (!(state.getBlock() instanceof ScopeBlock scope)) continue;
                    Vec3 eye = scope.eye(state, ahead);
                    if (eye != null) found.add(new Found(new Vector3d(corner.getX() + x + eye.x,
                            corner.getY() + y + eye.y, corner.getZ() + z + eye.z), scope.zoom(part.getLevel(), corner.offset(x, y, z), state)));
                }
            }
        }
        return found;
    }

    private boolean near(Sight other) {
        return zoom == other.zoom && at().distanceSquared(other.x, other.y, other.z) < STILL * STILL;
    }

    private static boolean before(Vector3d at, Sight best) {
        if (Math.abs(at.y - best.y) > SAME) return at.y > best.y;
        if (Math.abs(at.z - best.z) > SAME) return at.z > best.z;
        return Math.abs(at.x) < Math.abs(best.x) - SAME;
    }

    private static double rounded(double value) {
        return Math.round(value * 1.0E6) / 1.0E6;
    }
}
