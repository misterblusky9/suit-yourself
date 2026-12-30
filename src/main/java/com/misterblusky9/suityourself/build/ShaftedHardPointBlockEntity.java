package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.block.ModBlockEntities;
import com.simibubi.create.content.equipment.armor.BacktankUtil;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class ShaftedHardPointBlockEntity extends GeneratingKineticBlockEntity {
    public static final float SPEED = 32.0F;
    public static final float STRESS_CAPACITY = 8.0F;
    public static final int TICKS_PER_AIR = 20;
    private static final String DRIVEN = "Driven";
    private static final Map<ServerPlayer, Long> BREATHED = new WeakHashMap<>();

    private boolean driven;

    public ShaftedHardPointBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHAFTED_HARD_POINT.get(), pos, state);
    }

    @Override
    public void initialize() {
        super.initialize();
        if (level.isClientSide || isVirtual()) return;
        ShaftedHardPointBlock.updatePower(getBlockState(), level, worldPosition);
        driven = powered() && !tanks(wearer()).isEmpty();
        updateGeneratedRotation();
    }

    @Override
    public void tick() {
        super.tick();
        if (level.isClientSide || isVirtual()) return;
        ServerPlayer wearer = powered() ? wearer() : null;
        List<ItemStack> tanks = tanks(wearer);
        if (driven == tanks.isEmpty()) {
            driven = !driven;
            updateGeneratedRotation();
        }
        if (driven) breathe(wearer, tanks.getFirst());
    }

    private boolean powered() {
        return getBlockState().getValue(ShaftedHardPointBlock.POWERED);
    }

    private @Nullable ServerPlayer wearer() {
        ServerPlayer wearer = CarriedBuilds.wearer(level, worldPosition);
        return wearer != null && wearer.isAlive() && !wearer.isSpectator() ? wearer : null;
    }

    private static List<ItemStack> tanks(@Nullable ServerPlayer wearer) {
        return wearer == null ? List.of() : BacktankUtil.getAllWithAir(wearer);
    }

    private void breathe(ServerPlayer wearer, ItemStack tank) {
        long now = level.getGameTime();
        if (now % TICKS_PER_AIR != 0 || wearer.hasInfiniteMaterials()) return;
        Long last = BREATHED.put(wearer, now);
        if (last == null || last != now) BacktankUtil.consumeAir(wearer, tank, 1);
    }

    @Override
    public float getGeneratedSpeed() {
        return driven ? convertToDirection(-SPEED, ShaftedHardPointBlock.front(getBlockState())) : 0.0F;
    }

    @Override
    public float calculateAddedStressCapacity() {
        lastCapacityProvided = STRESS_CAPACITY;
        return STRESS_CAPACITY;
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        tag.putBoolean(DRIVEN, driven);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        driven = tag.getBoolean(DRIVEN);
        super.read(tag, registries, clientPacket);
    }
}
