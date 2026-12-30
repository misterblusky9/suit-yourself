package com.misterblusky9.suityourself.compat.simulated.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.misterblusky9.suityourself.compat.simulated.live.ShipForces;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.entities.diagram.DiagramEntity;
import dev.simulated_team.simulated.network.packets.contraption_diagram.DiagramDataPacket;
import foundry.veil.api.network.VeilPacketManager;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(DiagramEntity.class)
public abstract class DiagramForcesMixin {
    @WrapOperation(method = "postPhysicsTick", at = @At(value = "INVOKE", target = "Lfoundry/veil/api/network/VeilPacketManager$PacketSink;sendPacket([Lnet/minecraft/network/protocol/common/custom/CustomPacketPayload;)V"))
    private static void suityourself$nameShip(VeilPacketManager.PacketSink player, CustomPacketPayload[] packets, Operation<Void> original, @Local ServerSubLevel subLevel) {
        original.call(player, new CustomPacketPayload[]{new ShipForces(subLevel.getUniqueId(), (DiagramDataPacket) packets[0])});
    }
}
