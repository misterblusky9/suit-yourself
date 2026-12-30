package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.api.SuitYourselfApi;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllBlocks;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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

public class HatDummyBlock extends Block {
    static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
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
    public static final BooleanProperty UPRIGHT = BooleanProperty.create("upright");
    private static final VoxelShape UPRIGHT_SHAPE = Shapes.or(Block.box(0.0, 12.0, 0.0, 16.0, 16.0, 16.0),
            Block.box(5.2, 0.0, 5.2, 10.533, 12.0, 10.533));
    private static final VoxelShape HARD_POINT_SHAPE = Shapes.or(Block.box(0.0, 0.0, 0.0, 16.0, 16.0, 4.0),
            Block.box(5.2, 5.2, 4.0, 10.533, 10.533, 16.0));

    public HatDummyBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HARD_POINT, false).setValue(UPRIGHT, false));
    }

    public static BlockState hardPoint(boolean upright) {
        return ModBlocks.HARD_POINT.get().defaultBlockState().setValue(UPRIGHT, upright);
    }

    public static boolean isDummy(BlockState state) {
        return state.getBlock() instanceof HatDummyBlock;
    }

    public static boolean isMount(BlockState state) {
        return isDummy(state) && !ShaftedHardPointBlock.isShafted(state);
    }

    public static boolean isHardPoint(BlockState state) {
        return state.getBlock() instanceof HatDummyBlock && state.getValue(HARD_POINT);
    }

    public static boolean isScaffold(BlockState state) {
        return state.getBlock() instanceof HatDummyBlock && !state.getValue(HARD_POINT);
    }

    public static boolean isNeck(BlockGetter level, BlockPos pos) {
        if (!isScaffold(level.getBlockState(pos))) return false;
        if (!isScaffold(level.getBlockState(pos.above())) && !isScaffold(level.getBlockState(pos.below()))) return true;
        boolean west = isScaffold(level.getBlockState(pos.west()));
        boolean east = isScaffold(level.getBlockState(pos.east()));
        return !(west && east) && !isScaffold(level.getBlockState(pos.west(2))) && !isScaffold(level.getBlockState(pos.east(2)));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HARD_POINT, UPRIGHT);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        if (!state.getValue(HARD_POINT)) return Shapes.block();
        return state.getValue(UPRIGHT) ? UPRIGHT_SHAPE : HARD_POINT_SHAPE;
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
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        return isHardPoint(state) && AllBlocks.SHAFT.isIn(stack)
                ? ShaftedHardPointBlock.attach(stack, state, level, pos, player)
                : ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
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
        if (SuitYourselfApi.any(extension -> extension.holds(level, pos))) return;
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
