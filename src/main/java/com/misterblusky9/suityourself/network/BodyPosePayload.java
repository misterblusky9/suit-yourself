package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.SuitYourself;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;

public record BodyPosePayload(int entity, @Nullable Quaterniond orientation) implements CustomPacketPayload {
    public static final Type<BodyPosePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "body_pose"));

    public static final StreamCodec<FriendlyByteBuf, BodyPosePayload> STREAM_CODEC =
            StreamCodec.of(BodyPosePayload::write, BodyPosePayload::read);

    private static void write(FriendlyByteBuf buf, BodyPosePayload payload) {
        buf.writeVarInt(payload.entity);
        buf.writeBoolean(payload.orientation != null);
        if (payload.orientation == null) return;
        buf.writeFloat((float) payload.orientation.x);
        buf.writeFloat((float) payload.orientation.y);
        buf.writeFloat((float) payload.orientation.z);
        buf.writeFloat((float) payload.orientation.w);
    }

    private static BodyPosePayload read(FriendlyByteBuf buf) {
        int entity = buf.readVarInt();
        if (!buf.readBoolean()) return new BodyPosePayload(entity, null);
        return new BodyPosePayload(entity, new Quaterniond(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readFloat()));
    }

    @Override
    public Type<BodyPosePayload> type() {
        return TYPE;
    }
}
