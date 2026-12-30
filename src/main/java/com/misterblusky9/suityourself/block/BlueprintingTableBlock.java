package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.build.BuildHostBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.PieceKind;
import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.suityourself.menu.BlueprintingTableMenu;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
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
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaterniond;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;

public class BlueprintingTableBlock extends BuildHostBlock {
    public static final MapCodec<BlueprintingTableBlock> CODEC = simpleCodec(BlueprintingTableBlock::new);
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(4, 0, 4, 12, 2, 12), Block.box(5, 2, 5, 11, 11, 11),
            Block.box(0, 11, 0, 16, 14, 16));
    private static final List<SiteSpec> SITES = Stream.concat(Stream.of(PieceKind.HARD_POINT),
                    Arrays.stream(Handle.values()).map(Handle::kind).distinct())
            .flatMap(kind -> kind.bones().stream()).map(bone -> new SiteSpec(0, bone)).toList();

    public BlueprintingTableBlock(Properties properties) {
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

    @Override
    public boolean activatedBy(ItemStack stack) {
        return stack.getItem() instanceof HardPointItem || Handle.of(stack) != null;
    }

    @Override
    public List<SiteSpec> sites(BlockState state) {
        return SITES;
    }

    @Override
    public boolean accepts(SiteSpec site, ItemStack stack) {
        return site.bone().kind() == PieceKind.of(stack);
    }

    @Override
    public int scaffoldSize() {
        return 3;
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
        return new Vec3(0.5, BlueprintingTableBlockEntity.FLOAT_HEIGHT, 0.5);
    }

    @Override
    public Quaterniond orientation(BlockState state) {
        return new Quaterniond();
    }

    @Override
    protected BlockEntityType<? extends BuildHostBlockEntity> blockEntityType() {
        return ModBlockEntities.BLUEPRINTING_TABLE.get();
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!player.isShiftKeyDown() && player.mayBuild()
                && level.getBlockEntity(pos) instanceof BlueprintingTableBlockEntity table) {
            if (activatedBy(stack)) return table.exchange(player, hand, 0);
            if (hand == InteractionHand.MAIN_HAND && stack.isEmpty() && activatedBy(player.getOffhandItem()))
                return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    static boolean picksUp(Level level, BlockPos pos, Player player) {
        ItemStack held = player.getMainHandItem();
        return player.isShiftKeyDown() && player.mayBuild() && (held.isEmpty() || held.is(ModItems.WRENCH.get()))
                && level.getBlockEntity(pos) instanceof BlueprintingTableBlockEntity table && !table.mounted().isEmpty();
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
                                               BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof BlueprintingTableBlockEntity table)) return InteractionResult.PASS;
        if (picksUp(level, pos, player)) return table.pickUp(player, 0);
        if (!level.isClientSide)
            player.openMenu(new SimpleMenuProvider((id, inventory, user) ->
                    new BlueprintingTableMenu(id, inventory, table), getName()));
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BlueprintingTableBlockEntity(pos, state);
    }
}
