package com.misterblusky9.suityourself.shots.mixin;

import net.minecraft.client.KeyboardHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
public abstract class DeafKeyboardMixin {
    @Inject(method = "setup", at = @At("HEAD"), cancellable = true)
    private void suityourself_shots$ignore(CallbackInfo info) {
        info.cancel();
    }
}
