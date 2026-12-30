package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.block.PieTinBlockEntity;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.HatDummyBlock;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

public class PieTinItem extends HandleItem {
    public PieTinItem(Properties properties) {
        super(Handle.PIE_TIN, properties);
    }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext use) {
        Player player = use.getPlayer();
        if (player == null || !player.isShiftKeyDown()) return InteractionResult.PASS;
        BlockPlaceContext context = new BlockPlaceContext(use);
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = ModBlocks.PIE_TIN.get().getStateForPlacement(context);
        if (!context.canPlace() || !player.mayUseItemAt(pos, context.getClickedFace(), stack) || onBuild(level, pos)
                || !level.isUnobstructed(state, pos, CollisionContext.of(player))) return InteractionResult.FAIL;
        if (level.isClientSide) return InteractionResult.SUCCESS;
        BlockSnapshot before = BlockSnapshot.create(level.dimension(), level, pos);
        if (!level.setBlock(pos, state, Block.UPDATE_ALL)) return InteractionResult.FAIL;
        if (EventHooks.onBlockPlace(player, before, context.getClickedFace())) {
            before.restore(Block.UPDATE_ALL);
            return InteractionResult.FAIL;
        }
        if (!(level.getBlockEntity(pos) instanceof PieTinBlockEntity tin)) return InteractionResult.FAIL;
        player.setItemInHand(use.getHand(), ItemStack.EMPTY);
        tin.place(player, 0, stack);
        SoundType sound = state.getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F,
                sound.getPitch() * 0.8F);
        level.gameEvent(GameEvent.BLOCK_PLACE, pos, GameEvent.Context.of(player, state));
        return InteractionResult.SUCCESS;
    }

    private static boolean onBuild(Level level, BlockPos pos) {
        SubLevel build = Sable.HELPER.getContaining(level, pos);
        return build != null && HatDummyBlock.isDummy(level.getBlockState(build.getPlot().getCenterBlock()));
    }
}
