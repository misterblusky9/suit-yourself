package com.misterblusky9.suityourself.compat.simulated.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagramPick;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.util.function.Predicate;

@Mixin(ProjectileUtil.class)
public abstract class DiagramHardPointPickMixin {
    @ModifyReturnValue(
            method = "getEntityHitResult(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/Vec3;Lnet/minecraft/world/phys/AABB;Ljava/util/function/Predicate;D)Lnet/minecraft/world/phys/EntityHitResult;",
            at = @At("RETURN")
    )
    private static EntityHitResult suityourself$diagramsOnBuilds(EntityHitResult found, Entity source, Vec3 start, Vec3 end,
                                                                 AABB box, Predicate<Entity> filter, double maxDistanceSquared) {
        if (!source.level().isClientSide()) return found;
        return HardPointDiagramPick.pick(source, start, end, filter, maxDistanceSquared, found);
    }
}
