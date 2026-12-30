package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.build.PlayerPostures;
import net.minecraft.world.entity.Pose;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

public record LimbPosePayload(int entity, PlayerLimbPoses.Snapshot snapshot) implements CustomPacketPayload {
    public static final Type<LimbPosePayload> TYPE = new Type<>(SuitYourself.id("limb_pose"));
    public static final StreamCodec<FriendlyByteBuf, LimbPosePayload> STREAM_CODEC = StreamCodec.of(LimbPosePayload::write, LimbPosePayload::read);
    private static void write(FriendlyByteBuf buf, LimbPosePayload payload) {
        buf.writeVarInt(payload.entity);
        var posture = payload.snapshot.posture();
        buf.writeBoolean(posture != null);
        if (posture != null) { buf.writeEnum(posture.pose()); buf.writeFloat(posture.pitch()); }
        for (int i = 1; i < PlayerLimbPoses.COUNT; i++) {
            var part = payload.snapshot.part(i);
            buf.writeBoolean(part != null);
            if (part != null) {
                buf.writeFloat(part.swing()); buf.writeFloat(part.raise()); buf.writeFloat(part.authority());
                if (i == PlayerLimbPoses.TORSO) buf.writeEnum(part.frame());
            }
        }
    }
    private static LimbPosePayload read(FriendlyByteBuf buf) {
        int id = buf.readVarInt();
        PlayerPostures.Hold posture = null;
        if (buf.readBoolean()) {
            Pose pose = buf.readEnum(Pose.class);
            float pitch = buf.readFloat();
            if (PlayerPostures.locomotor(pose) && Float.isFinite(pitch)) posture = new PlayerPostures.Hold(pose, pitch);
        }
        var parts = new PlayerLimbPoses.Drive[PlayerLimbPoses.COUNT];
        for (int i = 1; i < parts.length; i++) if (buf.readBoolean()) {
            float swing = buf.readFloat(), raise = buf.readFloat(), authority = buf.readFloat();
            var frame = i == PlayerLimbPoses.TORSO ? buf.readEnum(PlayerLimbPoses.TorsoFrame.class)
                    : PlayerLimbPoses.TorsoFrame.GRAVITY;
            if (Float.isFinite(swing) && Float.isFinite(raise) && Float.isFinite(authority) && authority > 0)
                parts[i] = new PlayerLimbPoses.Drive(swing, raise, Math.min(1, authority), frame);
        }
        return new LimbPosePayload(id, new PlayerLimbPoses.Snapshot(parts, posture));
    }
    @Override public Type<LimbPosePayload> type() { return TYPE; }
}
