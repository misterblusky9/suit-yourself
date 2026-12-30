package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.ModItems;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class HardPointBlock extends HatDummyBlock {
    public static final MapCodec<HardPointBlock> CODEC = simpleCodec(HardPointBlock::new);

    public HardPointBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(HARD_POINT, true));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModItems.HARD_POINT.get());
    }
}
