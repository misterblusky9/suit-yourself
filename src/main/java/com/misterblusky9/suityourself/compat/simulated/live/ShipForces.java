package com.misterblusky9.suityourself.compat.simulated.live;

import com.misterblusky9.suityourself.compat.simulated.live.client.ClientForces;
import dev.simulated_team.simulated.network.packets.contraption_diagram.DiagramDataPacket;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.util.UUID;

public record ShipForces(UUID subLevel, DiagramDataPacket data) implements CustomPacketPayload {
    public static final Type<ShipForces> TYPE = new Type<>(LiveDiagrams.id("ship_forces"));
    public static final StreamCodec<RegistryFriendlyByteBuf, ShipForces> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, ShipForces::subLevel,
            DiagramDataPacket.CODEC, ShipForces::data,
            ShipForces::new);

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(TYPE, STREAM_CODEC, (forces, context) -> ClientForces.receive(forces));
    }

    @Override
    public Type<ShipForces> type() {
        return TYPE;
    }
}
