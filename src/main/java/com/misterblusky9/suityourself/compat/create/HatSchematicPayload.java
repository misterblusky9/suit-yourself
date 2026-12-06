package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;

public record HatSchematicPayload(BlockPos stand, BlockPos anchor, int rotation, int mirror) implements CustomPacketPayload {
    public static final Type<HatSchematicPayload> TYPE = new Type<>(SuitYourself.id("hat_schematic_place"));

    public static final StreamCodec<ByteBuf, HatSchematicPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, HatSchematicPayload::stand,
            BlockPos.STREAM_CODEC, HatSchematicPayload::anchor,
            ByteBufCodecs.VAR_INT, HatSchematicPayload::rotation,
            ByteBufCodecs.VAR_INT, HatSchematicPayload::mirror,
            HatSchematicPayload::new);

    public void handle(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        Rotation[] rotations = Rotation.values();
        Mirror[] mirrors = Mirror.values();
        if (rotation < 0 || rotation >= rotations.length || mirror < 0 || mirror >= mirrors.length || !level.isLoaded(stand)
                || !player.canInteractWithBlock(stand, 4.0D)) return;
        if (level.getBlockEntity(stand) instanceof BuildHostBlockEntity host)
            HatSchematicPlacement.place(level, player, host, anchor, rotations[rotation], mirrors[mirror]);
    }

    @Override
    public Type<HatSchematicPayload> type() {
        return TYPE;
    }
}
