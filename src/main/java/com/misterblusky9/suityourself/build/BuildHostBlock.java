package com.misterblusky9.suityourself.build;

import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.block.BlockSubLevelAssemblyListener;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;

import java.util.List;

public abstract class BuildHostBlock extends BaseEntityBlock implements BlockSubLevelAssemblyListener {
    public static final BooleanProperty ACTIVE = BooleanProperty.create("active");
    private static final ThreadLocal<Integer> MOVING = ThreadLocal.withInitial(() -> 0);

    public static void beginMove() {
        MOVING.set(MOVING.get() + 1);
    }

    public static void endMove() {
        MOVING.set(MOVING.get() - 1);
    }

    protected BuildHostBlock(Properties properties) {
        super(properties);
    }

    public abstract boolean activatedBy(ItemStack stack);

    public record SiteSpec(int slot, Bone bone) {}

    public boolean startsBuilds(SiteSpec site) {
        return true;
    }

    public boolean accepts(SiteSpec site, ItemStack stack) {
        return true;
    }

    private static final List<SiteSpec> HAT_SITES = List.of(new SiteSpec(0, Bone.HEAD));

    public List<SiteSpec> sites(BlockState state) {
        return HAT_SITES;
    }

    public int slots() {
        return 1;
    }

    public int slotFor(ItemStack stack) {
        return activatedBy(stack) ? 0 : -1;
    }

    public boolean activatedBy(int slot, ItemStack stack) {
        return slotFor(stack) == slot;
    }

    public Vec3 siteAnchor(BlockState state, SiteSpec site) {
        return anchor(state);
    }

    public Quaterniond siteOrientation(BlockState state, SiteSpec site) {
        return orientation(state);
    }

    protected int takenSlot(BlockState state, BlockPos pos, BlockHitResult hit) {
        return -1;
    }

    public BlockPos hostPos(BlockState state, BlockPos pos) {
        return pos;
    }

    public @Nullable Bone.Part partAt(BuildHostBlockEntity host, BlockState state, Vec3 point) {
        return null;
    }

    public abstract int scaffoldSize();

    public abstract BlockState scaffold();

    public boolean guidesPlacement() {
        return true;
    }

    public abstract Vec3 anchor(BlockState state);

    public abstract Quaterniond orientation(BlockState state);

    protected abstract BlockEntityType<? extends BuildHostBlockEntity> blockEntityType();

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) {
        SubLevel selected = Sable.HELPER.getContaining(context.getLevel(), context.getClickedPos());
        return selected != null
                && HatDummyBlock.isDummy(context.getLevel().getBlockState(selected.getPlot().getCenterBlock()));
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        int slot = slotFor(stack);
        if (!(level.getBlockEntity(hostPos(state, pos)) instanceof BuildHostBlockEntity host) || slot < 0)
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (player.isShiftKeyDown() || host.isActive(slot)) return ItemInteractionResult.CONSUME;
        if (!player.mayBuild()) return ItemInteractionResult.FAIL;
        return host.assemble(player, hand, slot);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (!player.isShiftKeyDown()) return InteractionResult.PASS;
        if (level.getBlockEntity(hostPos(state, pos)) instanceof BuildHostBlockEntity host)
            return host.take(player, takenSlot(state, pos, hit));
        return InteractionResult.PASS;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moving) {
        if (!state.is(newState.getBlock()) && !moving && MOVING.get() == 0
                && level.getBlockEntity(pos) instanceof BuildHostBlockEntity host) host.removeChild();
        super.onRemove(state, level, pos, newState, moving);
    }

    @Override
    public void afterMove(ServerLevel original, ServerLevel destination, BlockState state,
                          BlockPos oldPos, BlockPos newPos) {
        if (destination.getBlockEntity(newPos) instanceof BuildHostBlockEntity host) host.moved();
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
                                                                             BlockEntityType<T> type) {
        if (level.isClientSide) return createTickerHelper(type, blockEntityType(), BuildHostBlockEntity::clientTick);
        return createTickerHelper(type, blockEntityType(), BuildHostBlockEntity::tick);
    }
}
