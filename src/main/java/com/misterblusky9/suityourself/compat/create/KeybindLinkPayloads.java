package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.SuitYourself;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

import java.util.List;

public final class KeybindLinkPayloads {
    private static final StreamCodec<ByteBuf, String> NAME = ByteBufCodecs.stringUtf8(KeybindLinks.MAX_NAME);
    private static final StreamCodec<ByteBuf, List<String>> NAMES = NAME.apply(ByteBufCodecs.list(KeybindLinks.MAX_KEYS));

    public record Bind(BlockPos pos, String modifier, String key, boolean consume) implements CustomPacketPayload {
        public static final Type<Bind> TYPE = new Type<>(SuitYourself.id("keybind_link_bind"));
        public static final StreamCodec<ByteBuf, Bind> STREAM_CODEC = StreamCodec.composite(
                BlockPos.STREAM_CODEC, Bind::pos,
                NAME, Bind::modifier,
                NAME, Bind::key,
                ByteBufCodecs.BOOL, Bind::consume,
                Bind::new);

        public void handle(ServerPlayer player) {
            if (player.isSpectator() || !player.level().isLoaded(pos) || !player.canInteractWithBlock(pos, 4.0D)) return;
            if (!KeybindLinks.validModifier(modifier)) return;
            if (player.level().getBlockEntity(pos) instanceof KeybindLinkBlockEntity link) link.bind(modifier, key, consume);
        }

        @Override
        public Type<Bind> type() {
            return TYPE;
        }
    }

    public record Bound(List<String> bindings, List<String> consumed) implements CustomPacketPayload {
        public static final Type<Bound> TYPE = new Type<>(SuitYourself.id("keybind_link_bound"));
        public static final StreamCodec<ByteBuf, Bound> STREAM_CODEC = StreamCodec.composite(
                NAMES, Bound::bindings,
                NAMES, Bound::consumed,
                Bound::new);

        @Override
        public Type<Bound> type() {
            return TYPE;
        }
    }

    public record Held(List<String> bindings) implements CustomPacketPayload {
        public static final Type<Held> TYPE = new Type<>(SuitYourself.id("keybind_link_held"));
        public static final StreamCodec<ByteBuf, Held> STREAM_CODEC = NAMES.map(Held::new, Held::bindings);

        @Override
        public Type<Held> type() {
            return TYPE;
        }
    }

    public record Active(boolean on) implements CustomPacketPayload {
        public static final Type<Active> TYPE = new Type<>(SuitYourself.id("keybind_link_active"));
        public static final StreamCodec<ByteBuf, Active> STREAM_CODEC = ByteBufCodecs.BOOL.map(Active::new, Active::on);

        @Override
        public Type<Active> type() {
            return TYPE;
        }
    }

    private KeybindLinkPayloads() {}
}
