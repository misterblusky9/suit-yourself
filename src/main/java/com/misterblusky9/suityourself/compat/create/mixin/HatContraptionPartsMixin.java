package com.misterblusky9.suityourself.compat.create.mixin;

import com.misterblusky9.suityourself.compat.create.HatContraptionParts;
import net.minecraft.world.level.LevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "dev.engine_room.flywheel.impl.visualization.VisualizationManagerImpl", remap = false)
public abstract class HatContraptionPartsMixin {
    @Inject(method = "supportsVisualization", at = @At("HEAD"), cancellable = true, remap = false)
    private static void suityourself$drawContraptionParts(LevelAccessor level, CallbackInfoReturnable<Boolean> cir) {
        if (HatContraptionParts.drawing()) cir.setReturnValue(false);
    }
}
