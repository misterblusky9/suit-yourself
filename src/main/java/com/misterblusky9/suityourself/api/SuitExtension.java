package com.misterblusky9.suityourself.api;

import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.UUID;

public interface SuitExtension {
    default boolean locks(ItemStack hat, Player player) {
        return false;
    }

    default boolean sealed(ItemStack hat) {
        return false;
    }

    default void stripped(ItemStack hat) {}

    default boolean prune(ServerLevel level, ServerSubLevel hat) {
        return false;
    }

    default boolean holds(ServerLevel level, BlockPos pos) {
        return false;
    }

    default void store(CompoundTag saved, ServerSubLevel hat) {}

    default void restore(@Nullable ServerSubLevel hat, CompoundTag saved) {}

    default void converted(ServerSubLevel build) {}

    default void relinked(ServerLevel level, CompoundTag saved, Map<UUID, ServerSubLevel> parts) {}

    default void closing(ServerSubLevel hat) {}

    default void stamp(CompoundTag mirror, @Nullable CompoundTag userData) {}

    default void carry(ServerSubLevel before, ServerSubLevel after) {}

    default void hosted(UUID token) {}

    default boolean publish(UUID token, ServerSubLevel hat) {
        return false;
    }

    default void snapshot(CompoundTag mirror, ServerSubLevel hat) {}

    default void forget(UUID token) {}

    default void disassemble(ServerSubLevel build) {}

    default boolean isSeat(BlockState state) {
        return false;
    }

    default boolean wrenchable(BlockState state) {
        return false;
    }
}
