package com.misterblusky9.suityourself.compat.create.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.misterblusky9.suityourself.client.BuildAim;
import com.simibubi.create.content.equipment.goggles.GoggleOverlayRenderer;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = GoggleOverlayRenderer.class, remap = false)
public abstract class GoggleTargetMixin {
    @WrapMethod(method = "renderOverlay")
    private static void suityourself$aimAtBuilds(GuiGraphics graphics, DeltaTracker delta, Operation<Void> original) {
        Minecraft minecraft = Minecraft.getInstance();
        HitResult before = minecraft.hitResult;
        minecraft.hitResult = BuildAim.aimed();
        try {
            original.call(graphics, delta);
        } finally {
            minecraft.hitResult = before;
        }
    }
}
