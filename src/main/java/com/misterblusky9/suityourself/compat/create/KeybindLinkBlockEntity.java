package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.item.HeldBuildItem;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class KeybindLinkBlockEntity extends SmartBlockEntity {
    private String modifier = KeybindLinks.NO_MODIFIER;
    private String key = KeybindLinks.UNBOUND;
    private boolean consume;

    public KeybindLinkBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {}

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide()) return;
        String binding = binding();
        ServerPlayer wearer = binding == null ? null : CarriedBuilds.wearer(level, worldPosition);
        boolean on = false;
        if (wearer != null && wearer.isAlive()) {
            boolean worn = !(CarriedBuilds.carrier(level, worldPosition).getItem() instanceof HeldBuildItem);
            KeybindLinks.claim(wearer, binding, consume, worn);
            on = KeybindLinks.held(wearer, binding);
        }
        BlockState state = getBlockState();
        if (state.getValue(KeybindLinkBlock.POWERED) == on) return;
        level.setBlock(worldPosition, state.setValue(KeybindLinkBlock.POWERED, on), Block.UPDATE_ALL);
        level.updateNeighborsAt(worldPosition.relative(state.getValue(KeybindLinkBlock.FACING).getOpposite()), state.getBlock());
    }

    public @Nullable String binding() {
        return KeybindLinks.binding(modifier, key);
    }

    public String modifier() {
        return modifier;
    }

    public String key() {
        return key;
    }

    public boolean consume() {
        return consume;
    }

    public void bind(String modifier, String key, boolean consume) {
        this.modifier = modifier;
        this.key = key;
        this.consume = consume;
        notifyUpdate();
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        writeBinding(tag);
    }

    @Override
    public void writeSafe(CompoundTag tag, HolderLookup.Provider registries) {
        super.writeSafe(tag, registries);
        writeBinding(tag);
    }

    void writeBinding(CompoundTag tag) {
        tag.putString("Modifier", modifier);
        tag.putString("Key", key);
        tag.putBoolean("Consume", consume);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        modifier = tag.contains("Modifier") ? tag.getString("Modifier") : KeybindLinks.NO_MODIFIER;
        key = tag.contains("Key") ? tag.getString("Key") : KeybindLinks.UNBOUND;
        consume = tag.getBoolean("Consume");
    }
}
