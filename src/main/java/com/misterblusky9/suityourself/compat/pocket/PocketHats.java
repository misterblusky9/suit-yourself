package com.misterblusky9.suityourself.compat.pocket;

import com.misterblusky9.suityourself.build.HatDummyBlock;
import com.misterblusky9.pocket.compat.Hats;
import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.api.SuitExtension;
import com.misterblusky9.suityourself.api.SuitYourselfApi;
import com.misterblusky9.suityourself.block.ModBlockEntities;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.BuildHostBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.HatDummyBlock;
import com.misterblusky9.suityourself.build.HatLocks;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.item.ModDataComponents;
import com.misterblusky9.suityourself.item.ModItems;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniondc;
import org.joml.Vector3dc;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public final class PocketHats implements Hats.Bridge, SuitExtension {
    private record Pending(ServerLevel level, BlockPos pos) {}

    private static final Deque<Pending> STANDS = new ArrayDeque<>();

    public static void register(IEventBus modBus) {
        PocketHats compat = new PocketHats();
        Hats.install(compat);
        SuitYourselfApi.register(compat);
        aliasLegacyIds();
        NeoForge.EVENT_BUS.addListener(PocketHats::onChunkLoad);
        NeoForge.EVENT_BUS.addListener(PocketHats::onServerTick);
        NeoForge.EVENT_BUS.addListener(PocketHeldBuilds::register);
    }

    private static ResourceLocation pocket(String path) {
        return ResourceLocation.fromNamespaceAndPath("pocket", path);
    }

    private static void aliasLegacyIds() {
        ModBlocks.BLOCKS.addAlias(pocket("hat_stand"), SuitYourself.id("hat_stand"));
        ModBlocks.BLOCKS.addAlias(pocket("hatters_stand"), SuitYourself.id("hat_stand"));
        ModBlocks.BLOCKS.addAlias(pocket("tall_hat_stand"), SuitYourself.id("tall_hat_stand"));
        ModBlocks.BLOCKS.addAlias(pocket("pocket_dummy"), SuitYourself.id("hat_dummy"));
        ModBlocks.BLOCKS.addAlias(pocket("hatters_head_tile"), SuitYourself.id("hat_dummy"));
        ModBlocks.BLOCKS.addAlias(pocket("dummy_head"), SuitYourself.id("dummy_head"));
        ModBlocks.BLOCKS.addAlias(pocket("dummy_wall_head"), SuitYourself.id("dummy_wall_head"));
        ModItems.ITEMS.addAlias(pocket("hat_stand"), SuitYourself.id("hat_stand"));
        ModItems.ITEMS.addAlias(pocket("hatters_stand"), SuitYourself.id("hat_stand"));
        ModItems.ITEMS.addAlias(pocket("tall_hat_stand"), SuitYourself.id("tall_hat_stand"));
        ModItems.ITEMS.addAlias(pocket("dummy_head"), SuitYourself.id("dummy_head"));
        ModItems.ITEMS.addAlias(pocket("skull_cap"), SuitYourself.id("skull_cap"));
        ModItems.ITEMS.addAlias(pocket("hat_sleeve"), SuitYourself.id("skull_cap"));
        ModBlockEntities.BLOCK_ENTITIES.addAlias(pocket("hat_stand"), SuitYourself.id("hat_stand"));
        ModBlockEntities.BLOCK_ENTITIES.addAlias(pocket("hatters_stand"), SuitYourself.id("hat_stand"));
        ModItems.ARMOR_MATERIALS.addAlias(pocket("skull_cap"), SuitYourself.id("skull_cap"));
        for (String component : List.of("skin_layer", "name_egg", "headwear_layer", "hat_spin",
                "first_person_rendered", "custom_sprite"))
            ModDataComponents.COMPONENTS.addAlias(pocket(component), SuitYourself.id(component));
    }

    private static void onChunkLoad(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        for (BlockEntity entity : chunk.getBlockEntities().values())
            if (entity instanceof BuildHostBlockEntity stand && Hats.isLegacyHat(stand.getActivator()))
                STANDS.add(new Pending(level, stand.getBlockPos()));
    }

    private static void onServerTick(ServerTickEvent.Pre event) {
        while (!STANDS.isEmpty()) {
            Pending pending = STANDS.poll();
            if (!pending.level().isLoaded(pending.pos())
                    || !(pending.level().getBlockEntity(pending.pos()) instanceof BuildHostBlockEntity stand)) continue;
            BlockPos pos = stand.getBlockPos();
            stand.editActivator(hat -> {
                ItemStack plain = Hats.convertLegacy(pending.level(), hat, filled -> Containers.dropItemStack(
                        pending.level(), pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, filled));
                return plain == null ? hat : plain;
            });
        }
    }

    @Override
    public boolean isHat(@Nullable SubLevel subLevel) {
        if (subLevel == null) return false;
        if (subLevel.getLevel().isClientSide) return PocketHatsClient.isHat(subLevel);
        return CarriedBuilds.belongsToHat(subLevel);
    }

    @Override
    public boolean onStand(@Nullable SubLevel subLevel) {
        if (subLevel == null) return false;
        if (subLevel.getLevel().isClientSide) return PocketHatsClient.onStand(subLevel);
        ServerSubLevel root = Hosted.rootOf(subLevel);
        return BuildSites.isAttached(root != null ? root : subLevel);
    }

    @Override
    public boolean isDummy(BlockState state) {
        return HatDummyBlock.isDummy(state);
    }

    @Override
    public boolean takesGlue(Level level, BlockPos pos) {
        return HatDummyBlock.isHardPoint(level.getBlockState(pos)) || HatDummyBlock.isNeck(level, pos);
    }

    @Override
    public void wake(ServerLevel level, BlockPos pos) {
        if (takesGlue(level, pos)) BuildSites.wake(level, pos);
    }

    @Override
    public boolean holds(ServerLevel level, BlockPos pos) {
        return Hats.holdsGlue(level, pos);
    }

    @Override
    public @Nullable ServerSubLevel standBuild(ServerSubLevel found) {
        ServerSubLevel root = Hosted.rootOf(found);
        ServerSubLevel hat = root != null ? root : found;
        return BuildSites.hostOf(hat) != null ? hat : null;
    }

    @Override
    public @Nullable ServerSubLevel release(ServerSubLevel standBuild, Player player, Predicate<ServerSubLevel> ready) {
        BuildHostBlockEntity host = BuildSites.hostOf(standBuild);
        ServerSubLevel released = host == null ? null : host.release(player, ready);
        int[] anchor = released == null ? null : BuildSites.anchor(released.getUserDataTag());
        if (anchor != null) Hats.anchorReleased(released, anchor);
        return released;
    }

    @Override
    public @Nullable ServerSubLevel unfold(ServerSubLevel part) {
        return BuildSites.unfold(part);
    }

    @Override
    public boolean locked(Level level, BlockPos pos, Player player) {
        return HatLocks.locked(level, pos, player);
    }

    @Override
    public @Nullable Hats.Stand standBase(Level level, BlockHitResult hit) {
        return view(HatLocks.base(level, hit));
    }

    @Override
    public @Nullable Hats.Stand standAt(Level level, BlockPos pos) {
        BuildHostBlockEntity stand = HatLocks.standAt(level, pos);
        return view(stand != null ? stand : HatLocks.standOf(level, pos));
    }

    @Override
    public boolean locks(Hats.Stand stand, Player player) {
        return stand instanceof View view && HatLocks.locks(view.stand, player);
    }

    @Override
    public @Nullable ServerSubLevel liveHat(@Nullable UUID token) {
        return token == null ? null : BuildSites.live(token);
    }

    @Override
    public @Nullable SubLevel mirror(@Nullable UUID token) {
        return PocketHatsClient.mirror(token);
    }

    private static @Nullable Hats.Stand view(@Nullable BuildHostBlockEntity stand) {
        return stand == null ? null : new View(stand);
    }

    private record View(BuildHostBlockEntity stand) implements Hats.Stand {
        @Override
        public BlockPos pos() {
            return stand.getBlockPos();
        }

        @Override
        public ItemStack activator() {
            return stand.getActivator();
        }

        @Override
        public void edit(UnaryOperator<ItemStack> change) {
            stand.editActivator(change);
        }

        @Override
        public @Nullable UUID hat() {
            return stand.getHat();
        }

        @Override
        public int size() {
            return ((BuildHostBlock) stand.getBlockState().getBlock()).scaffoldSize();
        }

        @Override
        public int[] offset() {
            return stand.getOffset();
        }
    }

    @Override
    public @Nullable UUID token(ItemStack stack) {
        return Pieces.lead(stack);
    }

    @Override
    public ItemStack plain(ItemStack stack) {
        return BuildHostBlockEntity.plain(stack);
    }

    @Override
    public @Nullable ItemStack duplicate(ServerLevel level, ItemStack stack) {
        return BuildSites.duplicate(level, stack);
    }

    @Override
    public void discardClone(ServerLevel level, UUID token) {
        BuildSites.discardClone(level, token);
    }

    @Override
    public boolean mount(ServerSubLevel target, Set<UUID> riders, UUID small, Quaterniondc orientation,
                         Vector3dc smallAnchor, Vector3dc targetAnchor) {
        return BuildSites.mount(target, riders, small, orientation, smallAnchor, targetAnchor);
    }

    @Override
    public boolean locks(ItemStack hat, Player player) {
        return Hats.sealLocks(hat, player);
    }

    @Override
    public boolean sealed(ItemStack hat) {
        return Hats.sealed(hat);
    }

    @Override
    public void stripped(ItemStack hat) {
        Hats.stripSeal(hat);
    }

    @Override
    public boolean prune(ServerLevel level, ServerSubLevel hat) {
        return Hats.pruneWelds(level, hat);
    }

    @Override
    public void store(CompoundTag saved, ServerSubLevel hat) {
        Hats.storeAlignment(saved, hat);
        Hats.storeWelds(saved, hat);
    }

    @Override
    public void relinked(ServerLevel level, CompoundTag saved, Map<UUID, ServerSubLevel> parts) {
        Hats.restoreWelds(level, saved, parts);
    }

    @Override
    public void closing(ServerSubLevel hat) {
        Hats.forgetWelds(hat);
    }

    @Override
    public void restore(@Nullable ServerSubLevel hat, CompoundTag saved) {
        Hats.restoreAlignment(hat, saved);
    }

    @Override
    public void stamp(CompoundTag mirror, @Nullable CompoundTag userData) {
        Hats.stampAlignment(mirror, userData);
    }

    @Override
    public void carry(ServerSubLevel before, ServerSubLevel after) {
        Hats.carryAlignment(before, after);
    }

    @Override
    public void disassemble(ServerSubLevel build) {
        Hats.disassembleHelms(build);
    }

    private PocketHats() {}
}
