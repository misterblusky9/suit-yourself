package com.misterblusky9.suityourself.mixin.client;

import com.misterblusky9.suityourself.SuitYourselfConfig;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.client.HarnessCamera;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class HarnessCameraMixin {
    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/Camera;setPosition(DDD)V", ordinal = 0, shift = At.Shift.AFTER))
    private void suityourself$centreHarnessView(BlockGetter level, Entity entity, boolean detached,
                                                boolean thirdPersonReverse, float partialTick, CallbackInfo ci) {
        if (detached && SuitYourselfConfig.suitCamera() && (HarnessCamera.active(entity) || BodyPoses.get(entity, partialTick) != null)) setPosition(HarnessCamera.centre(entity, partialTick));
    }
}
