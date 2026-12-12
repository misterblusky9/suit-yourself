package com.misterblusky9.suityourself.network;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.ToolPermissions;
import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.suityourself.item.ModItems;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;

public record HardPointPayload(BlockPos host, int site, boolean mount) implements CustomPacketPayload {
    public static final Type<HardPointPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, "hard_point"));

    public static final StreamCodec<RegistryFriendlyByteBuf, HardPointPayload> STREAM_CODEC = StreamCodec.of(
            (buf, packet) -> {
                BlockPos.STREAM_CODEC.encode(buf, packet.host());
                buf.writeVarInt(packet.site());
                buf.writeBoolean(packet.mount());
            },
            buf -> new HardPointPayload(BlockPos.STREAM_CODEC.decode(buf), buf.readVarInt(), buf.readBoolean()));

    @Override
    public Type<HardPointPayload> type() {
        return TYPE;
    }

    public void handle(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        if (!level.isLoaded(this.host) || !HatStandWrenchPayload.withinReach(player, level, this.host)
                || !(level.getBlockEntity(this.host) instanceof BuildHostBlockEntity entity)
                || !ToolPermissions.mayAlter(player, level, this.host)) return;
        BuildHostBlockEntity.Site site = entity.site(this.site);
        if (site == null || !site.bone().spot()) return;
        if (this.mount) {
            InteractionHand hand = player.getMainHandItem().getItem() instanceof HardPointItem ? InteractionHand.MAIN_HAND
                    : player.getOffhandItem().getItem() instanceof HardPointItem ? InteractionHand.OFF_HAND : null;
            if (hand != null) entity.mountHardPoint(player, hand, site);
            return;
        }
        if (player.getMainHandItem().is(ModItems.WRENCH.get()) || player.getOffhandItem().is(ModItems.WRENCH.get()))
            entity.removeHardPoint(player, site);
    }
}
