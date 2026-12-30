package com.misterblusky9.suityourself.mixin.sable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.misterblusky9.suityourself.build.BuildEmissions;
import dev.ryanhcode.sable.api.entity.EntitySubLevelUtil;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(value = EntitySubLevelUtil.class, remap = false)
public abstract class BuildEmissionMixin {
    @WrapMethod(method = "kickEntity")
    private static void suityourself$leaveAtBuildScale(SubLevel subLevel, Entity entity, Operation<Void> original) {
        BuildEmissions.leave(subLevel, entity, () -> original.call(subLevel, entity));
    }
}
