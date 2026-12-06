package com.misterblusky9.suityourself.mixin.sable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.BuildHostBlock;
import dev.ryanhcode.sable.api.SubLevelAssemblyHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;

import java.util.ArrayList;
import java.util.List;

@Mixin(value = SubLevelAssemblyHelper.class, remap = false)
public abstract class SubLevelAssemblyDummyMixin {
    @WrapMethod(method = "moveBlocks")
    private static void suityourself$keepDummies(ServerLevel level, SubLevelAssemblyHelper.AssemblyTransform transform,
                                                 Iterable<BlockPos> blocks, Operation<Void> original) {
        List<BlockPos> movable = new ArrayList<>();
        for (BlockPos pos : blocks) {
            if (!level.getBlockState(pos).is(ModBlocks.HAT_DUMMY.get())) movable.add(pos);
        }
        if (movable.isEmpty()) return;
        BuildHostBlock.beginMove();
        try {
            original.call(level, transform, movable);
        } finally {
            BuildHostBlock.endMove();
        }
    }
}
