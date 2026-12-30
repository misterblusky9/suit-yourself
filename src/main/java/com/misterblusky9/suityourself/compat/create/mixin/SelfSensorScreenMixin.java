package com.misterblusky9.suityourself.compat.create.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.misterblusky9.suityourself.compat.create.SelfSensorBlockEntity;
import com.misterblusky9.suityourself.compat.create.SelfSensors;
import com.misterblusky9.suityourself.compat.create.SelfSensorsClient;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import java.util.List;

@Mixin(value = DisplayLinkScreen.class, remap = false)
public abstract class SelfSensorScreenMixin {
    @Shadow
    private DisplayLinkBlockEntity blockEntity;

    @WrapOperation(method = "initGathererOptions", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/api/behaviour/display/DisplaySource;getAll(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Ljava/util/List;"))
    private List<DisplaySource> suityourself$playerStates(LevelAccessor level, BlockPos pos, Operation<List<DisplaySource>> original) {
        return blockEntity instanceof SelfSensorBlockEntity ? SelfSensors.sources() : original.call(level, pos);
    }

    @WrapOperation(method = "initGathererOptions", at = @At(value = "INVOKE",
            target = "Lcom/simibubi/create/api/behaviour/display/DisplayTarget;get(Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lcom/simibubi/create/api/behaviour/display/DisplayTarget;"))
    private DisplayTarget suityourself$redstoneSignal(LevelAccessor level, BlockPos pos, Operation<DisplayTarget> original) {
        return blockEntity instanceof SelfSensorBlockEntity ? SelfSensorsClient.REDSTONE : original.call(level, pos);
    }
}
