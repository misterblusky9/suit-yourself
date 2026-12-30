package com.misterblusky9.suityourself.mixin.sable;

import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.HatDummyBlock;
import com.misterblusky9.suityourself.build.ShaftedHardPointBlock;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LevelChunk.class)
public abstract class HatDummyProtectionMixin {
    @Inject(method = "setBlockState(Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;Z)Lnet/minecraft/world/level/block/state/BlockState;",
            at = @At("HEAD"), cancellable = true)
    private void suityourself$protectDummy(BlockPos pos, BlockState replacement, boolean moving,
                                      CallbackInfoReturnable<BlockState> cir) {
        LevelChunk chunk = (LevelChunk) (Object) this;
        if (HatDummyBlock.editing() || !(chunk.getLevel() instanceof ServerLevel level)) return;
        BlockState previous = chunk.getBlockState(pos);
        if (!HatDummyBlock.isDummy(previous) || previous == replacement) return;
        SubLevel build = Sable.HELPER.getContaining(level, pos);
        if (BuildSites.isAttached(build) || ShaftedHardPointBlock.isShafted(previous) && CarriedBuilds.belongsToHat(build))
            cir.setReturnValue(previous);
    }
}
