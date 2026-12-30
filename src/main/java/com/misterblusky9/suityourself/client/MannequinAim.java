package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.MannequinBlock;
import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import dev.ryanhcode.sable.Sable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;

public final class MannequinAim {
    private static boolean looking;
    private static @Nullable HitResult aimed;
    private static @Nullable HitResult beyond;

    public static boolean looking() {
        return looking;
    }

    public static HitResult through(HitResult hit) {
        ClientLevel level = Minecraft.getInstance().level;
        if (looking || level == null || !(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK)
            return hit;
        BlockState state = level.getBlockState(block.getBlockPos());
        if (!(state.getBlock() instanceof MannequinBlock mannequin)) return hit;
        if (hit == aimed && beyond != null) return beyond;
        BlockPos host = mannequin.hostPos(state, block.getBlockPos());
        boolean dressed = level.getBlockEntity(host) instanceof MannequinBlockEntity entity
                && entity.dressedAt(hit.getLocation());
        aimed = hit;
        beyond = dressed ? look(level, host, block) : hit;
        return beyond;
    }

    public static HitResult outlined(HitResult hit) {
        HitResult past = through(hit);
        return past.getType() == HitResult.Type.MISS ? hit : past;
    }

    private static HitResult look(ClientLevel level, BlockPos host, BlockHitResult hit) {
        Minecraft minecraft = Minecraft.getInstance();
        HitResult before = minecraft.hitResult;
        Entity picked = minecraft.crosshairPickEntity;
        HitResult found;
        looking = true;
        try {
            MannequinBlock.passing(host, () ->
                    minecraft.gameRenderer.pick(minecraft.getTimer().getGameTimeDeltaPartialTick(true)));
            found = minecraft.hitResult;
        } finally {
            looking = false;
            minecraft.hitResult = before;
            minecraft.crosshairPickEntity = picked;
        }
        return found instanceof BlockHitResult block && found.getType() == HitResult.Type.BLOCK
                && host.equals(BuildMirrors.standHost(Sable.HELPER.getContaining(level, block.getBlockPos()))) ? found
                : BlockHitResult.miss(hit.getLocation(), hit.getDirection(), hit.getBlockPos());
    }

    private MannequinAim() {}
}
