package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.block.HatStandBlock;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.HatLocks;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;

public record HatStandTogglesPayload(BlockPos pos, boolean headwear, boolean firstPerson) implements CustomPacketPayload {
    public static final Type<HatStandTogglesPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "hat_stand_toggles")
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, HatStandTogglesPayload> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, HatStandTogglesPayload::pos,
            ByteBufCodecs.BOOL, HatStandTogglesPayload::headwear,
            ByteBufCodecs.BOOL, HatStandTogglesPayload::firstPerson,
            HatStandTogglesPayload::new
    );

    @Override
    public Type<HatStandTogglesPayload> type() {
        return TYPE;
    }

    public void handle(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(this.pos) || !HatStandWrenchPayload.withinReach(player, level, this.pos)) return;
        BlockState state = level.getBlockState(this.pos);
        if (!(state.getBlock() instanceof HatStandBlock block)
                || !(level.getBlockEntity(block.standPos(state, this.pos)) instanceof HatStandBlockEntity stand)
                || stand.getActivator().isEmpty() || !player.mayBuild() || HatLocks.locks(stand, player)) return;
        if (stand.isHeadwearShown() != this.headwear) stand.showHeadwear(this.headwear);
        if (stand.isFirstPersonRendered() != this.firstPerson) stand.showFirstPerson(this.firstPerson);
    }
}
