package com.misterblusky9.suityourself.block;

import com.mojang.serialization.MapCodec;
import net.createmod.catnip.placement.IPlacementHelper;
import net.createmod.catnip.placement.PlacementHelpers;
import net.createmod.catnip.placement.PlacementOffset;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.function.Predicate;

public final class BrassScopeBlock extends ScopeBlock {
    public static final MapCodec<BrassScopeBlock> CODEC = simpleCodec(BrassScopeBlock::new);
    public static final EnumProperty<Part> PART = EnumProperty.create("part", Part.class);
    public static final int MAX_LENGTH = 5;
    private static final int PLACEMENT_HELPER = PlacementHelpers.register(new RunPlacement());
    private static final VoxelShape ALONG_X = Block.box(0, 1, 1, 16, 15, 15);
    private static final VoxelShape ALONG_Z = Block.box(1, 1, 0, 15, 15, 16);

    public BrassScopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(PART, Part.SINGLE));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(PART));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.X ? ALONG_X : ALONG_Z;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        BlockState against = context.getLevel().getBlockState(context.getClickedPos().relative(face.getOpposite()));
        Direction facing = against.is(this) && against.getValue(FACING).getAxis() == face.getAxis()
                ? against.getValue(FACING) : context.getHorizontalDirection();
        return joined(defaultBlockState().setValue(FACING, facing), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        return direction.getAxis() == state.getValue(FACING).getAxis() ? joined(state, level, pos) : state;
    }

    private static BlockState joined(BlockState state, BlockGetter level, BlockPos pos) {
        Direction facing = state.getValue(FACING);
        boolean ahead = continues(level.getBlockState(pos.relative(facing)), facing);
        boolean behind = continues(level.getBlockState(pos.relative(facing.getOpposite())), facing);
        return state.setValue(PART, ahead ? behind ? Part.MIDDLE : Part.BACK : behind ? Part.FRONT : Part.SINGLE);
    }

    private static boolean continues(BlockState state, Direction facing) {
        return state.getBlock() instanceof BrassScopeBlock && state.getValue(FACING) == facing;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        IPlacementHelper helper = PlacementHelpers.get(PLACEMENT_HELPER);
        if (player.isShiftKeyDown() || !player.mayBuild() || !helper.matchesItem(stack))
            return super.useItemOn(stack, state, level, pos, player, hand, hit);
        return helper.getOffset(player, level, state, pos, hit)
                .placeInWorld(level, (BlockItem) stack.getItem(), player, hand, hit);
    }

    @Override
    public @Nullable Vec3 eye(BlockState state, Direction ahead) {
        Direction facing = state.getValue(FACING);
        if (facing.getAxis() != ahead.getAxis()) return null;
        Part part = state.getValue(PART);
        return part == Part.SINGLE || part == (facing == ahead ? Part.BACK : Part.FRONT) ? rear(ahead, 0.5) : null;
    }

    @Override
    public double zoom(BlockGetter level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(FACING);
        return 2.0 + run(level, pos, facing, facing) + run(level, pos, facing.getOpposite(), facing);
    }

    private static int run(BlockGetter level, BlockPos from, Direction along, Direction facing) {
        int run = 0;
        while (run < MAX_LENGTH && continues(level.getBlockState(from.relative(along, run + 1)), facing)) run++;
        return run;
    }

    private static final class RunPlacement implements IPlacementHelper {
        @Override
        public Predicate<ItemStack> getItemPredicate() {
            return stack -> stack.getItem() instanceof BlockItem item && item.getBlock() instanceof BrassScopeBlock;
        }

        @Override
        public Predicate<BlockState> getStatePredicate() {
            return state -> state.getBlock() instanceof BrassScopeBlock;
        }

        @Override
        public PlacementOffset getOffset(Player player, Level level, BlockState state, BlockPos pos, BlockHitResult ray) {
            Direction facing = state.getValue(FACING);
            Direction along = ray.getDirection() == facing.getOpposite() ? ray.getDirection() : facing;
            BlockPos end = pos;
            int length = 1 + run(level, pos, along.getOpposite(), facing);
            for (int ahead = run(level, pos, along, facing); ahead > 0; ahead--) {
                end = end.relative(along);
                length++;
            }
            BlockPos target = end.relative(along);
            if (length + 1 + run(level, target, along, facing) > MAX_LENGTH
                    || !level.getBlockState(target).canBeReplaced()) return PlacementOffset.fail();
            return PlacementOffset.success(target, placed -> placed.hasProperty(PART)
                    ? joined(placed.setValue(FACING, facing), level, target) : placed);
        }
    }

    public enum Part implements StringRepresentable {
        SINGLE, FRONT, MIDDLE, BACK;

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
