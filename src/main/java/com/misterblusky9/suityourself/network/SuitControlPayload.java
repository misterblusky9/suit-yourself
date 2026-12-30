package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.SuitYourself;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record SuitControlPayload(int action) implements CustomPacketPayload {
    public static final int INPUT_OFF = 0, INPUT_ON = 1, TOGGLE_FLIGHT = 2, FLIGHT_OFF = 3, FLIGHT_ON = 4, REQUEST_FLIGHT = 5;
    public static final Type<SuitControlPayload> TYPE = new Type<>(SuitYourself.id("suit_control"));
    public static final StreamCodec<ByteBuf, SuitControlPayload> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SuitControlPayload::action, SuitControlPayload::new);
    @Override public Type<SuitControlPayload> type() { return TYPE; }
}
