package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.HatDummyBlock;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ClientSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

public final class BuildAim {
    public static @Nullable HitResult aimed() {
        HitResult hovered = hovered();
        return hovered != null ? hovered : resolve(Minecraft.getInstance().hitResult);
    }

    public static @Nullable HitResult hovered() {
        HitResult hovered = FreeCursor.hovered();
        return hovered instanceof BlockHitResult || hovered instanceof EntityHitResult ? hovered : null;
    }

    public static @Nullable HitResult resolve(@Nullable HitResult hit) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || hit instanceof PartHit || !(hit instanceof BlockHitResult block)
                || hit.getType() != HitResult.Type.BLOCK) return hit;
        BlockPos pos = block.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (HatDummyBlock.isScaffold(state)) {
            BuildHostBlockEntity.Site site = site(level, pos);
            if (site == null) return hit;
            BlockPos host = site.host().getBlockPos();
            return new PartHit(Vec3.atCenterOf(host), block.getDirection(), host, site.host(), site.bone().part());
        }
        if (!(state.getBlock() instanceof BuildHostBlock hostBlock)) return hit;
        BlockPos host = hostBlock.hostPos(state, pos);
        if (!(level.getBlockEntity(host) instanceof BuildHostBlockEntity entity)) return hit;
        Bone.Part part = hostBlock.partAt(entity, state, hit.getLocation());
        return part == null ? new BlockHitResult(hit.getLocation(), block.getDirection(), host, block.isInside())
                : new PartHit(hit.getLocation(), block.getDirection(), host, entity, part);
    }

    public static boolean onBuild(@Nullable HitResult hit) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) return false;
        return level.getBlockState(block.getBlockPos()).getBlock() instanceof BuildHostBlock
                || BuildMirrors.standHost(Sable.HELPER.getContaining(level, block.getBlockPos())) != null;
    }

    public static Vec3 seen(HitResult hit) {
        Minecraft minecraft = Minecraft.getInstance();
        Vec3 at = hit.getLocation();
        if (!onBuild(hit) || !(Sable.HELPER.getContaining(minecraft.level, ((BlockHitResult) hit).getBlockPos())
                instanceof ClientSubLevel part)) return at;
        Vector3d seen = part.renderPose(minecraft.getTimer().getGameTimeDeltaPartialTick(true))
                .transformPosition(new Vector3d(at.x, at.y, at.z));
        return new Vec3(seen.x, seen.y, seen.z);
    }

    private static @Nullable BuildHostBlockEntity.Site site(Level level, BlockPos pos) {
        SubLevel part = Sable.HELPER.getContaining(level, pos);
        BlockPos host = BuildMirrors.standHost(part);
        return host != null && level.getBlockEntity(host) instanceof BuildHostBlockEntity entity
                ? entity.site(BuildMirrors.standSite(part)) : null;
    }

    private BuildAim() {}
}
