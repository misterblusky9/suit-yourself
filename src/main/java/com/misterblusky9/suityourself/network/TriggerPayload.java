package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.SuitYourself;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record TriggerPayload(int entity, boolean down) implements CustomPacketPayload {
    public static final Type<TriggerPayload> TYPE = new Type<>(SuitYourself.id("trigger"));

    public static final StreamCodec<RegistryFriendlyByteBuf, TriggerPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, TriggerPayload::entity,
            ByteBufCodecs.BOOL, TriggerPayload::down,
            TriggerPayload::new);

    @Override
    public Type<TriggerPayload> type() {
        return TYPE;
    }
}
