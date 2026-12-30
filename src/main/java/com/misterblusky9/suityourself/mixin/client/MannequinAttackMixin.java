package com.misterblusky9.suityourself.mixin.client;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.misterblusky9.suityourself.client.MannequinAim;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

@Mixin(Minecraft.class)
public abstract class MannequinAttackMixin {
    @Shadow public @Nullable HitResult hitResult;

    @WrapMethod(method = "startAttack")
    private boolean suityourself$punchPast(Operation<Boolean> original) {
        HitResult before = hitResult;
        if (before != null) hitResult = MannequinAim.through(before);
        try {
            return original.call();
        } finally {
            hitResult = before;
        }
    }

    @WrapMethod(method = "continueAttack")
    private void suityourself$breakPast(boolean leftClick, Operation<Void> original) {
        HitResult before = hitResult;
        if (leftClick && before != null) hitResult = MannequinAim.through(before);
        try {
            original.call(leftClick);
        } finally {
            hitResult = before;
        }
    }
}
