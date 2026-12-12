package com.misterblusky9.suityourself.mixin;

import com.misterblusky9.suityourself.build.BodyPoses;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import org.joml.Quaterniond;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Entity.class)
abstract class BodyPoseEntityMixin {
    @Inject(method = "makeBoundingBox", at = @At("HEAD"), cancellable = true)
    private void suityourself$turnedBox(CallbackInfoReturnable<AABB> cir) {
        Entity self = (Entity) (Object) this;
        Quaterniond pose = BodyPoses.get(self);
        if (pose != null) cir.setReturnValue(BodyPoses.box(self, pose));
    }

    @Inject(method = "getEyeHeight()F", at = @At("HEAD"), cancellable = true)
    private void suityourself$turnedEyeHeight(CallbackInfoReturnable<Float> cir) {
        Entity self = (Entity) (Object) this;
        Quaterniond pose = BodyPoses.get(self);
        if (pose != null) cir.setReturnValue(BodyPoses.eyeHeight(self, pose));
    }

    @Inject(method = "getEyeY", at = @At("HEAD"), cancellable = true)
    private void suityourself$turnedEyeY(CallbackInfoReturnable<Double> cir) {
        Entity self = (Entity) (Object) this;
        Quaterniond pose = BodyPoses.get(self);
        if (pose != null) cir.setReturnValue(self.getY() + BodyPoses.eyeHeight(self, pose));
    }
}
