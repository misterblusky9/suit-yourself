package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.suityourself.SuitYourself;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;

public record HandheldDiagramPayload(InteractionHand hand, CompoundTag settings) implements CustomPacketPayload {
    public static final Type<HandheldDiagramPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "handheld_diagram_settings"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HandheldDiagramPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeBoolean(payload.hand() == InteractionHand.OFF_HAND);
                ByteBufCodecs.COMPOUND_TAG.encode(buf, payload.settings());
            },
            buf -> new HandheldDiagramPayload(buf.readBoolean() ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND,
                    ByteBufCodecs.COMPOUND_TAG.decode(buf)));

    @Override
    public Type<HandheldDiagramPayload> type() {
        return TYPE;
    }

    public void handle(ServerPlayer player) {
        ItemStack stack = player.getItemInHand(hand);
        if (!stack.is(HandheldDiagrams.ITEM.get()) || settings.sizeInBytes() > 65536) return;
        stack.set(HandheldDiagrams.SETTINGS.get(), settings.copy());
    }
}
