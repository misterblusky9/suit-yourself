package com.misterblusky9.suityourself.compat.simulated.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagrams;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramEntity;
import dev.simulated_team.simulated.network.packets.contraption_diagram.DiagramDataPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = DiagramEntity.class, remap = false)
public abstract class DiagramHardPointRigMixin {
    @Inject(method = "queueDiagramDataFor", at = @At("HEAD"), remap = false)
    private static void suityourself$recordRig(SubLevel subLevel, ServerPlayer player, CallbackInfo ci) {
        HardPointDiagrams.record(subLevel);
    }

    @WrapMethod(method = "makeDiagramDataPacket", remap = false)
    private static DiagramDataPacket suityourself$combineRig(ServerSubLevel subLevel, Operation<DiagramDataPacket> original) {
        HardPointDiagrams.Rig rig = HardPointDiagrams.rig(subLevel);
        if (rig == null) return original.call(subLevel);
        return HardPointDiagrams.combine(subLevel, rig, part -> original.call(part));
    }

    @Inject(method = "postPhysicsTick", at = @At("RETURN"), remap = false)
    private static void suityourself$stopRecording(Level level, CallbackInfo ci) {
        HardPointDiagrams.stopRecording(level);
    }
}
