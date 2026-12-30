package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.HatLocks;
import com.misterblusky9.suityourself.build.HeldBuilds;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

import java.util.UUID;

public record WearerContraptionUsePayload(UUID contraption, BlockPos pos, Direction face) implements CustomPacketPayload {
    public static final Type<WearerContraptionUsePayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "wearer_contraption_use"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WearerContraptionUsePayload> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, WearerContraptionUsePayload::contraption,
            BlockPos.STREAM_CODEC, WearerContraptionUsePayload::pos,
            Direction.STREAM_CODEC, WearerContraptionUsePayload::face,
            WearerContraptionUsePayload::new);

    @Override
    public Type<WearerContraptionUsePayload> type() {
        return TYPE;
    }

    public void handle(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive()
                || !(player.serverLevel().getEntity(contraption) instanceof AbstractContraptionEntity entity)
                || CarriedBuilds.wearer(entity.level(), entity.blockPosition()) != player
                || HatLocks.buildLocked(entity.level(), entity.blockPosition(), player)) return;
        use(player, entity, pos, face);
    }

    public static boolean use(Player player, AbstractContraptionEntity entity, BlockPos pos, Direction face) {
        var block = entity.getContraption() == null ? null : entity.getContraption().getBlocks().get(pos);
        if (block == null || !CarriedBuilds.wearerUsable(block.state())) return false;
        for (InteractionHand hand : HeldBuilds.hands(player))
            if (HeldBuilds.use(player, hand, as -> entity.handlePlayerInteraction(player, pos, face, as))) return true;
        return false;
    }
}
