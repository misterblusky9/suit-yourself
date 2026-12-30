package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.item.HardPointItem;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class PieTinBlockEntity extends BuildHostBlockEntity {
    public PieTinBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PIE_TIN.get(), pos, state);
    }

    @Override
    public double siteScale(Site site) {
        return HardPointItem.SCALE;
    }

    @Override
    public InteractionResult take(Player player, int slot) {
        if (!player.mayBuild()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        labelSlot(0);
        ItemStack result = items().extractItem(0, 1, false);
        if (!result.isEmpty()) {
            collected(player, result);
            if (player.getMainHandItem().isEmpty()) player.setItemInHand(InteractionHand.MAIN_HAND, result);
            else if (!player.getInventory().add(result)) player.drop(result, false);
        }
        server.removeBlock(worldPosition, false);
        return InteractionResult.SUCCESS;
    }
}
