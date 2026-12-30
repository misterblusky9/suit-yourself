package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.PieceKind;
import com.misterblusky9.suityourself.build.WearerRig;
import com.mojang.serialization.MapCodec;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;

public class MannequinBlock extends BuildHostBlock {
    public static final MapCodec<MannequinBlock> CODEC = simpleCodec(MannequinBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final VoxelShape LOWER = Shapes.or(Block.box(2, 0, 2, 14, 1, 14), Block.box(7, 1, 7, 9, 16, 9));
    private static final VoxelShape UPPER = Block.box(7, 0, 7, 9, 8, 9);
    private static final PieceKind[] SLOTS = {PieceKind.HEAD, PieceKind.CHEST, PieceKind.LEGS, PieceKind.FEET};
    private static final List<SiteSpec> SITES = sites();
    private static final ThreadLocal<BlockPos> PASSED = new ThreadLocal<>();

    public MannequinBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(ACTIVE, false).setValue(FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER));
    }

    private static List<SiteSpec> sites() {
        List<SiteSpec> sites = new ArrayList<>();
        for (int slot = 0; slot < SLOTS.length; slot++)
            for (Bone bone : SLOTS[slot].bones())
                if (bone != Bone.WAIST_BACK && (SLOTS[slot] != PieceKind.HEAD || bone.primary())) sites.add(new SiteSpec(slot, bone));
        for (int slot = 0; slot < SLOTS.length; slot++)
            if (SLOTS[slot] == PieceKind.HEAD)
                for (Bone bone : SLOTS[slot].bones()) if (bone.spot()) sites.add(new SiteSpec(slot, bone));
        for (int slot = 0; slot < SLOTS.length; slot++)
            if (SLOTS[slot] == PieceKind.LEGS) sites.add(new SiteSpec(slot, Bone.WAIST_BACK));
        return List.copyOf(sites);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(ACTIVE, FACING, HALF);
    }

    @Override
    public List<SiteSpec> sites(BlockState state) {
        return SITES;
    }

    @Override
    public boolean startsBuilds(SiteSpec site) {
        return site.bone() != Bone.HEAD;
    }

    @Override
    public int slots() {
        return SLOTS.length;
    }

    @Override
    public int slotFor(ItemStack stack) {
        PieceKind kind = PieceKind.of(stack);
        for (int slot = 0; slot < SLOTS.length; slot++) if (SLOTS[slot] == kind) return slot;
        return -1;
    }

    @Override
    public boolean activatedBy(ItemStack stack) {
        return slotFor(stack) >= 0;
    }

    @Override
    public int scaffoldSize() {
        return 8;
    }

    @Override
    public BlockState scaffold() {
        return ModBlocks.HAT_DUMMY.get().defaultBlockState();
    }

    private static Pose3d rest(BlockState state, SiteSpec site) {
        double yaw = state.hasProperty(FACING) ? state.getValue(FACING).toYRot() : 0.0;
        WearerRig.State figure = WearerRig.State.rest(new Vector3d(0.5, 0.0, 0.5), yaw, 1.0);
        return WearerRig.frame(figure, site.bone(), null, new Vector3d(), BuildSites.SUIT_SCALE);
    }

    @Override
    public Vec3 siteAnchor(BlockState state, SiteSpec site) {
        Pose3d pose = rest(state, site);
        return new Vec3(pose.position().x(), pose.position().y(), pose.position().z());
    }

    @Override
    public Quaterniond siteOrientation(BlockState state, SiteSpec site) {
        return new Quaterniond(rest(state, site).orientation());
    }

    @Override
    public Vec3 anchor(BlockState state) {
        return siteAnchor(state, SITES.getFirst());
    }

    @Override
    public Quaterniond orientation(BlockState state) {
        return siteOrientation(state, SITES.getFirst());
    }

    @Override
    public BlockPos hostPos(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    @Override
    public @Nullable Bone.Part partAt(BuildHostBlockEntity host, BlockState state, Vec3 point) {
        return host instanceof MannequinBlockEntity mannequin ? mannequin.bodyPartAt(point) : null;
    }

    @Override
    protected int takenSlot(BlockState state, BlockPos pos, BlockHitResult hit) {
        double height = hit.getLocation().y - hostPos(state, pos).getY();
        if (height >= 1.5) return 0;
        if (height >= 0.75) return 1;
        if (height >= 0.375) return 2;
        return 3;
    }

    public static void passing(BlockPos host, Runnable look) {
        PASSED.set(host);
        try {
            look.run();
        } finally {
            PASSED.remove();
        }
    }

    public @Nullable BlockHitResult clip(BlockGetter level, Vec3 from, Vec3 to, BlockPos pos, BlockState state,
                                         VoxelShape shape) {
        if (hostPos(state, pos).equals(PASSED.get())) return null;
        BlockHitResult pole = shape.clip(from, to, pos);
        if (shape.isEmpty() || !(level.getBlockEntity(hostPos(state, pos)) instanceof MannequinBlockEntity mannequin))
            return pole;
        BlockHitResult figure = mannequin.clipFigure(from, to, pos);
        if (pole == null || figure == null) return pole == null ? figure : pole;
        return from.distanceToSqr(pole.getLocation()) <= from.distanceToSqr(figure.getLocation()) ? pole : figure;
    }

    @Override
    protected BlockEntityType<? extends BuildHostBlockEntity> blockEntityType() {
        return ModBlockEntities.MANNEQUIN.get();
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER;
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxBuildHeight() - 1 || !level.getBlockState(pos.above()).canBeReplaced(context))
            return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) return canSupportCenter(level, pos.below(), Direction.UP);
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction direction, BlockState neighbor, LevelAccessor level,
                                     BlockPos pos, BlockPos neighborPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction == (half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN) && !neighbor.is(this)
                || direction == Direction.DOWN && !state.canSurvive(level, pos))
            return Blocks.AIR.defaultBlockState();
        return super.updateShape(state, direction, neighbor, level, pos, neighborPos);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos lower = pos.below();
            if (level.getBlockState(lower).is(this)) level.setBlock(lower, Blocks.AIR.defaultBlockState(), 35);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new MannequinBlockEntity(pos, state) : null;
    }
}
