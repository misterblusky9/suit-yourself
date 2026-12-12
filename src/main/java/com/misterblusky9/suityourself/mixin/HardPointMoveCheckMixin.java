package com.misterblusky9.suityourself.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.build.HardPointPush;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ServerGamePacketListenerImpl.class)
public abstract class HardPointMoveCheckMixin {
    @Shadow public ServerPlayer player;

    @ModifyExpressionValue(method = "handleMovePlayer",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/phys/Vec3;lengthSqr()D"))
    private double suityourself$allowHardPointSpeed(double expected) {
        return Math.max(expected, HardPointPush.allowance(this.player));
    }
}
