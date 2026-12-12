package com.misterblusky9.suityourself.mixin.client;

import com.misterblusky9.suityourself.client.PhysicsHarnessClient;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
abstract class HarnessViewMixin {
    @Inject(method = "turn", at = @At("HEAD"), cancellable = true)
    private void suityourself$turnHarnessView(double yRot, double xRot, CallbackInfo ci) {
        if ((Object) this instanceof LocalPlayer player && PhysicsHarnessClient.look(player, yRot, xRot)) ci.cancel();
    }
}
