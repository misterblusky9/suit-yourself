package com.misterblusky9.suityourself.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.client.MannequinAim;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(LevelRenderer.class)
public abstract class MannequinOutlineMixin {
    @ModifyExpressionValue(method = "renderLevel", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/Minecraft;hitResult:Lnet/minecraft/world/phys/HitResult;"))
    private @Nullable HitResult suityourself$outlinePast(@Nullable HitResult hit) {
        return hit == null ? null : MannequinAim.outlined(hit);
    }
}
