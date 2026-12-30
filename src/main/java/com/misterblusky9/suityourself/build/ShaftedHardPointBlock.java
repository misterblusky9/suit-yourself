package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.block.ModBlockEntities;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.foundation.block.IBE;
import dev.ryanhcode.sable.Sable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class ShaftedHardPointBlock extends HardPointBlock implements IBE<ShaftedHardPointBlockEntity>, IRotate {
    public static final MapCodec<ShaftedHardPointBlock> CODEC = simpleCodec(ShaftedHardPointBlock::new);
    public static final BooleanProperty POWERED = BlockStateProperties.POWERED;

    public ShaftedHardPointBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(POWERED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(POWERED));
    }

    public static boolean isShafted(BlockState state) {
        return state.getBlock() instanceof ShaftedHardPointBlock;
    }

    public static Direction front(BlockState state) {
        return state.getValue(UPRIGHT) ? Direction.UP : Direction.NORTH;
    }

    static ItemInteractionResult attach(ItemStack shaft, BlockState state, Level level, BlockPos pos, Player player) {
        if (!player.mayBuild()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        if (!BuildSites.isAttached(Sable.HELPER.getContaining(level, pos))) return ItemInteractionResult.FAIL;
        swap(level, pos, ModBlocks.SHAFTED_HARD_POINT.get().defaultBlockState().setValue(UPRIGHT, state.getValue(UPRIGHT)));
        shaft.consume(1, player);
        SoundType sound = AllBlocks.SHAFT.getDefaultState().getSoundType(level, pos, player);
        level.playSound(null, pos, sound.getPlaceSound(), SoundSource.BLOCKS, (sound.getVolume() + 1.0F) / 2.0F,
                sound.getPitch() * 0.8F);
        return ItemInteractionResult.SUCCESS;
    }

    static void swap(Level level, BlockPos pos, BlockState state) {
        swap(level, pos, state, Block.UPDATE_ALL);
    }

    static void swap(Level level, BlockPos pos, BlockState state, int flags) {
        beginEdit();
        try {
            level.setBlock(pos, state, flags);
        } finally {
            endEdit();
        }
    }

    static void updatePower(BlockState state, Level level, BlockPos pos) {
        if (state.getValue(POWERED) != level.hasNeighborSignal(pos)) swap(level, pos, state.cycle(POWERED), QUIET);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block block, BlockPos from, boolean moving) {
        if (!level.isClientSide) updatePower(state, level, pos);
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.block();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    @Override
    public InteractionResult onWrenched(BlockState state, UseOnContext context) {
        return InteractionResult.PASS;
    }

    @Override
    public InteractionResult onSneakWrenched(BlockState state, UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        Player player = context.getPlayer();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        if (!BuildSites.isAttached(Sable.HELPER.getContaining(level, pos))) return InteractionResult.PASS;
        swap(level, pos, hardPoint(state.getValue(UPRIGHT)));
        if (player != null && !player.hasInfiniteMaterials())
            player.getInventory().placeItemBackInInventory(AllBlocks.SHAFT.asStack());
        IWrenchable.playRemoveSound(level, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean hasShaftTowards(LevelReader level, BlockPos pos, BlockState state, Direction face) {
        return face == front(state);
    }

    @Override
    public Direction.Axis getRotationAxis(BlockState state) {
        return front(state).getAxis();
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        IBE.onRemove(state, level, pos, newState);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!CarriedBuilds.belongsToHat(Sable.HELPER.getContaining(level, pos))) level.removeBlock(pos, false);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public Class<ShaftedHardPointBlockEntity> getBlockEntityClass() {
        return ShaftedHardPointBlockEntity.class;
    }

    @Override
    public BlockEntityType<? extends ShaftedHardPointBlockEntity> getBlockEntityType() {
        return ModBlockEntities.SHAFTED_HARD_POINT.get();
    }
}
