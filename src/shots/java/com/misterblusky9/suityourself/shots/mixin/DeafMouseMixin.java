package com.misterblusky9.suityourself.shots.mixin;

import net.minecraft.client.MouseHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
public abstract class DeafMouseMixin {
    @Inject(method = {"setup", "grabMouse", "releaseMouse"}, at = @At("HEAD"), cancellable = true)
    private void suityourself_shots$ignore(CallbackInfo info) {
        info.cancel();
    }
}
