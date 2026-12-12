package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.block.ModBlocks;
import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class HatDummyBlock extends Block {
    private static final ThreadLocal<Integer> EDITING = ThreadLocal.withInitial(() -> 0);

    public static void beginEdit() { EDITING.set(EDITING.get() + 1); }

    public static void endEdit() {
        int depth = EDITING.get() - 1;
        if (depth == 0) EDITING.remove();
        else EDITING.set(depth);
    }

    public static boolean editing() { return EDITING.get() > 0; }

    public static final MapCodec<HatDummyBlock> CODEC = simpleCodec(HatDummyBlock::new);

    public static final BooleanProperty HARD_POINT = BooleanProperty.create("hard_point");
    private static final VoxelShape HARD_POINT_SHAPE = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 4.0),
            Block.box(5.2, 5.2, 4.0, 10.533, 10.533, 16.0));

    public HatDummyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HARD_POINT, false));
    }

    public static BlockState hardPoint() {
        return ModBlocks.HAT_DUMMY.get().defaultBlockState().setValue(HARD_POINT, true);
    }

    public static boolean isHardPoint(BlockState state) {
        return state.getBlock() instanceof HatDummyBlock && state.getValue(HARD_POINT);
    }

    public static boolean isScaffold(BlockState state) {
        return state.getBlock() instanceof HatDummyBlock && !state.getValue(HARD_POINT);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HARD_POINT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HARD_POINT) ? HARD_POINT_SHAPE : Shapes.block();
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.INVISIBLE;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (!(Sable.HELPER.getContaining(server, pos) instanceof ServerSubLevel child))
            return InteractionResult.PASS;
        BuildHostBlockEntity.Site site = BuildSites.siteOf(child);
        return site == null ? InteractionResult.PASS : site.host().take(player, site.slot());
    }

    @Override
    protected float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return 1.0F;
    }

    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) {
        return Shapes.empty();
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!(Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel child) || !BuildSites.isAttached(child))
            level.removeBlock(pos, false);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        return false;
    }

    @Override
    public boolean canEntityDestroy(BlockState state, BlockGetter level, BlockPos pos, Entity entity) {
        return false;
    }
}
