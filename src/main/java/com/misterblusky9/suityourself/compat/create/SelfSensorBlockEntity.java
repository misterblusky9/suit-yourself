package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.simibubi.create.compat.computercraft.ComputerCraftProxy;
import com.simibubi.create.content.contraptions.StructureTransform;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

public class SelfSensorBlockEntity extends DisplayLinkBlockEntity {
    private static final float LIT = 0.75F;

    private int signal;

    public SelfSensorBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Override
    public void addBehaviours(List<BlockEntityBehaviour> behaviours) {
        behaviours.add(computerBehaviour = ComputerCraftProxy.behaviour(this));
    }

    @Override
    public void tick() {
        super.tick();
        if (level == null || level.isClientSide() || isVirtual()) return;
        BlockState state = getBlockState();
        int next = reading();
        boolean on = next > 0;
        if (signal == next && state.getValue(DisplayLinkBlock.POWERED) == on) return;
        signal = next;
        setChanged();
        if (state.getValue(DisplayLinkBlock.POWERED) != on)
            level.setBlock(worldPosition, state.setValue(DisplayLinkBlock.POWERED, on), Block.UPDATE_ALL);
        else level.updateNeighborsAt(worldPosition, state.getBlock());
        level.updateNeighborsAt(worldPosition.relative(state.getValue(DisplayLinkBlock.FACING).getOpposite()), state.getBlock());
    }

    private int reading() {
        if (!(activeSource instanceof PlayerState state)) return 0;
        ServerPlayer wearer = CarriedBuilds.wearer(level, worldPosition);
        return wearer != null && wearer.isAlive() ? state.signal(wearer) : 0;
    }

    public int signal() {
        return signal;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putInt("Signal", signal);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        signal = tag.getInt("Signal");
    }

    @Override
    public void updateGatheredData() {}

    @Override
    public void onNoLongerPowered() {}

    @Override
    public void target(BlockPos targetPosition) {}

    @Override
    public void transform(BlockEntity be, StructureTransform transform) {}

    @Override
    public BlockPos getSourcePosition() {
        return worldPosition;
    }

    @Override
    public BlockPos getTargetPosition() {
        return worldPosition;
    }

    @Override
    public float getGlow(float partialTicks) {
        return getBlockState().getValue(DisplayLinkBlock.POWERED) ? LIT : super.getGlow(partialTicks);
    }
}
