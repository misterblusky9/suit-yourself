package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.build.BuildHostBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.HatDummyBlock;
import com.misterblusky9.suityourself.build.PieceKind;
import com.misterblusky9.suityourself.client.BuildMirrors;
import com.misterblusky9.suityourself.item.ModItems;
import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3dc;

import java.util.List;

public class PieTinBlock extends BuildHostBlock {
    public static final MapCodec<PieTinBlock> CODEC = simpleCodec(PieTinBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Shapes.join(Block.box(1, 0, 1, 15, 1, 15),
            Block.box(2, 0.5, 2, 14, 1, 14), BooleanOp.ONLY_FIRST);
    private static final List<SiteSpec> SITES = List.of(new SiteSpec(0, PieceKind.PIE_TIN.primary()));

    public PieTinBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, FACING);
    }

    public static @Nullable PieTinBlockEntity at(Level level, BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        if (entity == null && HatDummyBlock.isDummy(level.getBlockState(pos))) {
            SubLevel build = Sable.HELPER.getContaining(level, pos);
            if (build instanceof ServerSubLevel server) {
                entity = BuildSites.hostOf(server);
            } else if (level.isClientSide && build != null) {
                BlockPos host = BuildMirrors.host(build);
                entity = host == null ? null : level.getBlockEntity(host);
            }
        }
        return entity instanceof PieTinBlockEntity tin ? tin : null;
    }

    static boolean picksUp(Level level, BlockPos pos, Player player) {
        return player.isShiftKeyDown() && player.mayBuild() && player.getMainHandItem().isEmpty() && at(level, pos) != null;
    }

    @Override
    public boolean activatedBy(ItemStack stack) {
        return Handle.of(stack) == Handle.PIE_TIN;
    }

    @Override
    public List<SiteSpec> sites(BlockState state) {
        return SITES;
    }

    @Override
    public int scaffoldSize() {
        return SITES.getFirst().bone().dummy()[0];
    }

    @Override
    public BlockState scaffold() {
        return ModBlocks.HAT_DUMMY.get().defaultBlockState();
    }

    @Override
    public boolean guidesPlacement() {
        return false;
    }

    @Override
    public Vec3 anchor(BlockState state) {
        Vector3dc origin = Handle.PIE_TIN.origin();
        return new Vec3(origin.x() / 16.0, origin.y() / 16.0, origin.z() / 16.0);
    }

    @Override
    public Quaterniond orientation(BlockState state) {
        return new Quaterniond().rotateY(Math.toRadians(-state.getValue(FACING).toYRot()));
    }

    @Override
    protected BlockEntityType<? extends BuildHostBlockEntity> blockEntityType() {
        return ModBlockEntities.PIE_TIN.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        return new ItemStack(ModItems.PIE_TIN.get());
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PieTinBlockEntity(pos, state);
    }
}
