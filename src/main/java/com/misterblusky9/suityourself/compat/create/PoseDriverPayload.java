package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import com.misterblusky9.suityourself.build.ToolPermissions;
import com.misterblusky9.suityourself.network.HatStandWrenchPayload;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

public record PoseDriverPayload(BlockPos pos, int part) implements CustomPacketPayload {
    public static final int CYCLE_TORSO_FRAME = 0, CYCLE_TRANSITION = 6;
    public static final Type<PoseDriverPayload> TYPE = new Type<>(SuitYourself.id("pose_driver_toggle"));
    public static final StreamCodec<ByteBuf, PoseDriverPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, PoseDriverPayload::pos,
            ByteBufCodecs.VAR_INT, PoseDriverPayload::part, PoseDriverPayload::new);

    @Override
    public Type<PoseDriverPayload> type() { return TYPE; }

    public void handle(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if ((part != CYCLE_TORSO_FRAME && part != CYCLE_TRANSITION && (part < MannequinBlockEntity.RIGHT_ARM || part > MannequinBlockEntity.TORSO))
                || !level.isLoaded(pos) || !HatStandWrenchPayload.withinReach(player, level, pos)
                || !(level.getBlockEntity(pos) instanceof PoseDriverBlockEntity driver)) return;
        MannequinBlockEntity mannequin = driver.mannequin();
        if (mannequin == null || !ToolPermissions.mayAlter(player, level, mannequin.getBlockPos())
                || !ToolPermissions.mayAlter(player, level, pos)) return;
        if (part == CYCLE_TORSO_FRAME) driver.cycleTorsoFrame();
        else if (part == CYCLE_TRANSITION) driver.cycleTransition();
        else driver.toggle(part, mannequin);
    }
}
