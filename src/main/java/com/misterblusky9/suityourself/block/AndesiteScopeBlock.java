package com.misterblusky9.suityourself.block;

import com.mojang.serialization.MapCodec;
import com.simibubi.create.AllShapes;
import net.createmod.catnip.math.VoxelShaper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;

public final class AndesiteScopeBlock extends ScopeBlock {
    public static final MapCodec<AndesiteScopeBlock> CODEC = simpleCodec(AndesiteScopeBlock::new);
    public static final EnumProperty<Top> TOP = EnumProperty.create("top", Top.class);
    private static final double SIGHT_RISE = 2.5 / 16.0;

    public AndesiteScopeBlock(Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(TOP, Top.UP));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder.add(TOP));
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction face = context.getClickedFace();
        if (face.getAxis().isVertical())
            return super.getStateForPlacement(context).setValue(TOP, face == Direction.UP ? Top.UP : Top.DOWN);
        for (Direction looking : context.getNearestLookingDirections())
            if (looking.getAxis().isHorizontal() && looking.getAxis() != face.getAxis())
                return defaultBlockState().setValue(FACING, looking)
                        .setValue(TOP, face == looking.getClockWise() ? Top.RIGHT : Top.LEFT);
        return super.getStateForPlacement(context);
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return mirror == Mirror.NONE ? state : super.mirror(state, mirror).setValue(TOP, switch (state.getValue(TOP)) {
            case LEFT -> Top.RIGHT;
            case RIGHT -> Top.LEFT;
            default -> state.getValue(TOP);
        });
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(TOP).shape.get(state.getValue(FACING));
    }

    @Override
    public @Nullable Vec3 eye(BlockState state, Direction ahead) {
        Direction facing = state.getValue(FACING);
        if (facing.getAxis() != ahead.getAxis()) return null;
        return rear(ahead, 0.5).add(Vec3.atLowerCornerOf(state.getValue(TOP).of(facing).getNormal()).scale(SIGHT_RISE));
    }

    public enum Top implements StringRepresentable {
        UP, DOWN, LEFT, RIGHT;

        private final VoxelShaper shape = new AllShapes.Builder(box(1, 0, 0, 15, 3, 11))
                .add(box(2, 3, 6, 14, 4, 10)).add(box(4, 4, 7.5, 12, 14, 8.5)).forHorizontal(Direction.SOUTH);

        private Direction of(Direction facing) {
            return switch (this) {
                case UP -> Direction.UP;
                case DOWN -> Direction.DOWN;
                case LEFT -> facing.getCounterClockWise();
                case RIGHT -> facing.getClockWise();
            };
        }

        private VoxelShape box(double x1, double y1, double z1, double x2, double y2, double z2) {
            return switch (this) {
                case UP -> Block.box(x1, y1, z1, x2, y2, z2);
                case DOWN -> Block.box(16 - x2, 16 - y2, z1, 16 - x1, 16 - y1, z2);
                case LEFT -> Block.box(y1, 16 - x2, z1, y2, 16 - x1, z2);
                case RIGHT -> Block.box(16 - y2, x1, z1, 16 - y1, x2, z2);
            };
        }

        @Override
        public String getSerializedName() {
            return name().toLowerCase(Locale.ROOT);
        }
    }
}
