package com.misterblusky9.suityourself.mixin;

import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Player.class)
public interface PlayerPostureAccess {
    @Invoker("canPlayerFitWithinBlocksAndEntitiesWhen")
    boolean suityourself$canFit(Pose pose);
}
