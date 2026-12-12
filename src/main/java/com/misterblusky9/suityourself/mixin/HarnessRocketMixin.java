package com.misterblusky9.suityourself.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.item.PhysicsHarnessItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FireworkRocketEntity.class)
abstract class HarnessRocketMixin {
    @Shadow
    private LivingEntity attachedToEntity;

    @ModifyExpressionValue(method = "tick",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;getLookAngle()Lnet/minecraft/world/phys/Vec3;"))
    private Vec3 suityourself$alongBody(Vec3 look) {
        return PhysicsHarnessItem.worn(attachedToEntity) ? BodyPoses.heading(attachedToEntity, look) : look;
    }
}
