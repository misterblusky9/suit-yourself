package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.api.SuitSound;
import com.misterblusky9.suityourself.advancement.HatAdvancements;
import com.misterblusky9.suityourself.client.BuildMirrors;
import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.suityourself.api.SuitYourselfApi;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.suityourself.item.ModItems;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

public class BuildHostBlockEntity extends BlockEntity {
    static final String TOKEN = "suityourself_hat_token";
    static final String EPOCH = "suityourself_hat_epoch";
    static final String CREATOR = "suityourself_hat_creator";
    static final String NAME = "suityourself_hat_name";
    private static final int SAVE_TICKS = 600;

    public final class Site {
        private final int index;
        private final BuildHostBlock.SiteSpec spec;
        private @Nullable UUID hat;
        private int epoch;
        private @Nullable String creator;
        private int[] offset = new int[3];

        private Site(int index, BuildHostBlock.SiteSpec spec) {
            this.index = index;
            this.spec = spec;
        }

        public int index() { return index; }

        public int slot() { return spec.slot(); }

        public Bone bone() { return spec.bone(); }

        public @Nullable UUID hat() { return hat; }

        public int[] offset() { return offset; }

        public ItemStack stack() { return items.getStackInSlot(spec.slot()); }

        public boolean builds() {
            ItemStack stack = stack();
            return Pieces.mounted(stack, bone()) && BuildHostBlockEntity.this.host().accepts(spec, stack)
                    && (BuildHostBlockEntity.this.host().startsBuilds(spec) || Pieces.token(stack, bone()) != null);
        }

        public BuildHostBlockEntity host() { return BuildHostBlockEntity.this; }

        public double scale() { return siteScale(this); }

        public Vec3 centre() { return siteCentre(this); }

        public Quaterniond orientation() { return siteOrientation(this).mul(Pieces.turn(stack(), bone())); }

        public Vec3 centre(float partialTick) { return siteCentre(this, partialTick); }

        public Quaterniond orientation(float partialTick) {
            return siteOrientation(this, partialTick).mul(Pieces.turn(stack(), bone()));
        }

        private int[] scaffoldOrigin(ServerSubLevel child) {
            BlockPos origin = BuildSites.dummyOrigin(child, bone(), offset);
            return new int[] {origin.getX(), origin.getY(), origin.getZ()};
        }
    }

    private final List<Site> sites = new ArrayList<>();
    private @Nullable String placer;
    private boolean started;
    private boolean replacing;
    private final ItemStackHandler items;

    public BuildHostBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
        BuildHostBlock block = (BuildHostBlock) state.getBlock();
        List<BuildHostBlock.SiteSpec> specs = block.sites(state);
        for (int i = 0; i < specs.size(); i++) sites.add(new Site(i, specs.get(i)));
        items = new ItemStackHandler(block.slots()) {
            @Override
            public int getSlotLimit(int slot) {
                return 1;
            }

            @Override
            public boolean isItemValid(int slot, ItemStack stack) {
                return host().activatedBy(slot, stack);
            }

            @Override
            protected void onContentsChanged(int slot) {
                changed(slot);
            }
        };
    }


    public static @Nullable UUID token(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(TOKEN) ? data.getUnsafe().getUUID(TOKEN) : null;
    }

    public static boolean hasHat(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && (data.contains(TOKEN) || Pieces.anyBuilt(data.getUnsafe()));
    }

    public static int epoch(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(EPOCH) ? data.getUnsafe().getInt(EPOCH) : 0;
    }

    public static @Nullable String creator(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.contains(CREATOR) ? data.getUnsafe().getString(CREATOR) : null;
    }

    public static void stampCreator(ItemStack stack, String creator) {
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.putString(CREATOR, creator);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    public static void stampEpoch(ItemStack stack, int epoch) {
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (epoch == 0) data.remove(EPOCH);
        else data.putInt(EPOCH, epoch);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    public static void retoken(ItemStack stack, UUID token) {
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.putUUID(TOKEN, token);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    public static void restore(ItemStack stack, UUID token, int epoch) {
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.putUUID(TOKEN, token);
        if (epoch == 0) data.remove(EPOCH);
        else data.putInt(EPOCH, epoch);
        data.remove(CREATOR);
        data.remove(NAME);
        BuildSites.writeOffset(data, new int[3]);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    public static void writeLabel(CompoundTag data, @Nullable UUID token, int epoch, @Nullable String creator, int[] offset) {
        if (token == null) {
            data.remove(TOKEN);
            data.remove(EPOCH);
            data.remove(CREATOR);
            data.remove(NAME);
            data.remove(Pieces.UPRIGHT_ITEM);
            BuildSites.writeOffset(data, new int[3]);
            return;
        }
        data.putUUID(TOKEN, token);
        if (epoch == 0) data.remove(EPOCH);
        else data.putInt(EPOCH, epoch);
        if (creator == null) data.remove(CREATOR);
        else data.putString(CREATOR, creator);
        BuildSites.writeOffset(data, offset);
    }

    public static void strip(ItemStack stack) {
        if (!Pieces.any(stack) && token(stack) == null) return;
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        strip(data);
        if (data.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        SuitYourselfApi.each(extension -> extension.stripped(stack));
    }

    public static void strip(ItemStack stack, Bone bone) {
        if (Pieces.token(stack, bone) == null) return;
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        Pieces.write(data, bone, null, 0, null, new int[3]);
        if (data.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        if (bone.primary() || !Pieces.any(stack)) SuitYourselfApi.each(extension -> extension.stripped(stack));
    }

    public static boolean strip(CompoundTag data) {
        boolean bones = Pieces.clearBones(data);
        if (!data.hasUUID(TOKEN)) return bones;
        data.remove(TOKEN);
        data.remove(EPOCH);
        data.remove(CREATOR);
        data.remove(NAME);
        BuildSites.writeOffset(data, new int[3]);
        return true;
    }

    public static void empty(CompoundTag saved) {
        saved.remove("Hat");
        saved.remove("Offset");
        saved.remove("Creator");
        saved.remove("Epoch");
        saved.remove("Headwear");
        saved.remove("Sites");
        saved.remove("Items");
    }

    public static ItemStack plain(ItemStack stack) {
        if (token(stack) == null && !Pieces.any(stack)) return stack;
        ItemStack plain = stack.copy();
        strip(plain);
        return plain;
    }

    public static ItemStack withHatOf(ItemStack source, ItemStack target) {
        ItemStack result = target.copyWithCount(1);
        CompoundTag data = result.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.putUUID(TOKEN, token(source));
        if (epoch(source) != 0) data.putInt(EPOCH, epoch(source));
        if (creator(source) != null) data.putString(CREATOR, creator(source));
        BuildSites.writeOffset(data, BuildSites.offset(source));
        result.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return result;
    }


    public @Nullable UUID getHat() { return sites.getFirst().hat; }

    public ItemStack getActivator() { return items.getStackInSlot(0); }

    public IItemHandler items() { return items; }

    public void editActivator(UnaryOperator<ItemStack> edit) {
        items.setStackInSlot(0, edit.apply(getActivator().copy()));
    }

    public int[] getOffset() { return sites.getFirst().offset; }

    public List<Site> sites() { return sites; }

    public @Nullable Site site(int index) {
        return index >= 0 && index < sites.size() ? sites.get(index) : null;
    }

    public @Nullable Site siteFor(@Nullable UUID token) {
        if (token == null) return null;
        for (Site site : sites) if (token.equals(site.hat)) return site;
        return null;
    }

    public ItemStack stackIn(int slot) {
        return items.getStackInSlot(slot);
    }

    protected void stamp(ItemStack result) {}

    protected void animate() {}

    protected void serverTick() {}

    protected void tick() {}

    public Vec3 headCentre() {
        return host().anchor(getBlockState());
    }

    public Quaterniond orientation() {
        return host().orientation(getBlockState());
    }

    public Vec3 siteCentre(Site site) {
        return site.index == 0 && sites.size() == 1 ? headCentre() : host().siteAnchor(getBlockState(), site.spec);
    }

    public Quaterniond siteOrientation(Site site) {
        return site.index == 0 && sites.size() == 1 ? orientation() : host().siteOrientation(getBlockState(), site.spec);
    }

    public double siteScale(Site site) {
        return BuildSites.gridScale(site.stack(), site.bone());
    }

    public Vec3 siteCentre(Site site, float partialTick) {
        return siteCentre(site);
    }

    public Quaterniond siteOrientation(Site site, float partialTick) {
        return siteOrientation(site);
    }

    public boolean isActive() {
        for (int slot = 0; slot < items.getSlots(); slot++) if (!items.getStackInSlot(slot).isEmpty()) return true;
        return getBlockState().getValue(BuildHostBlock.ACTIVE);
    }

    public boolean isActive(int slot) {
        if (!items.getStackInSlot(slot).isEmpty()) return true;
        return items.getSlots() == 1 && getBlockState().getValue(BuildHostBlock.ACTIVE);
    }

    private BuildHostBlock host() {
        return (BuildHostBlock) getBlockState().getBlock();
    }

    private void setActive(boolean active) {
        if (!(level instanceof ServerLevel server)) return;
        BlockState current = server.getBlockState(worldPosition);
        if (current.getBlock() instanceof BuildHostBlock && current.getValue(BuildHostBlock.ACTIVE) != active)
            server.setBlock(worldPosition, current.setValue(BuildHostBlock.ACTIVE, active), 3);
        sync();
    }

    private boolean anyClaimed() {
        for (Site site : sites) if (site.hat != null) return true;
        return false;
    }

    private void scaffold(ServerLevel level, ServerSubLevel child, Site site, boolean create) {
        scaffold(level, child, site, create, false);
    }

    private void scaffold(ServerLevel level, ServerSubLevel child, Site site, boolean create, boolean glued) {
        int[] size = site.bone().dummy();
        BlockState mount = site.bone().hardPoint() ? HatDummyBlock.hardPoint(
                Pieces.upright(site.stack(), site.bone())) : host().scaffold();
        int flags = glued || site.bone() == Bone.PIE_TIN ? HatDummyBlock.QUIET : Block.UPDATE_CLIENTS;
        HatDummyBlock.beginEdit();
        try {
            BlockPos origin = BuildSites.dummyOrigin(child, site.bone(), site.offset);
            for (int x = 0; x < size[0]; x++) {
                for (int y = 0; y < size[1]; y++) {
                    for (int z = 0; z < size[2]; z++) {
                        BlockPos pos = origin.offset(x, y, z);
                        BlockState previous = level.getBlockState(pos);
                        if (create) {
                            if (previous.isAir() || HatDummyBlock.isMount(previous) && previous != mount)
                                level.setBlock(pos, mount, flags);
                        } else if (HatDummyBlock.isMount(previous)
                                && (glued || !SuitYourselfApi.any(extension -> extension.holds(level, pos)))) {
                            level.setBlock(pos, Blocks.AIR.defaultBlockState(), flags);
                        }
                    }
                }
            }
            child.getPlot().updateBoundingBox();
        } finally {
            HatDummyBlock.endEdit();
        }
    }

    private static @Nullable BlockState unshaft(ServerLevel level, ServerSubLevel child, Site site) {
        BlockPos pos = BuildSites.dummyOrigin(child, site.bone(), site.offset);
        BlockState state = level.getBlockState(pos);
        if (!site.bone().hardPoint() || !ShaftedHardPointBlock.isShafted(state)) return null;
        ShaftedHardPointBlock.swap(level, pos, HatDummyBlock.hardPoint(Pieces.upright(site.stack(), site.bone())),
                HatDummyBlock.QUIET);
        return state;
    }

    private static boolean dropAttached(ServerLevel level, ServerSubLevel child, Site site) {
        BlockPos pos = BuildSites.dummyOrigin(child, site.bone(), site.offset);
        level.updateNeighborsAt(pos, Blocks.AIR);
        Blocks.AIR.defaultBlockState().updateNeighbourShapes(level, pos, Block.UPDATE_ALL);
        return BuildSites.hasBlocks(child);
    }

    private static void reshaft(ServerLevel level, ServerSubLevel child, Site site, @Nullable BlockState shafted) {
        if (shafted != null)
            ShaftedHardPointBlock.swap(level, BuildSites.dummyOrigin(child, site.bone(), site.offset), shafted);
    }

    public ItemInteractionResult assemble(Player player, InteractionHand hand) {
        return assemble(player, hand, 0);
    }

    public ItemInteractionResult assemble(Player player, InteractionHand hand, int slot) {
        if (!(level instanceof ServerLevel)) return ItemInteractionResult.SUCCESS;
        if (isActive(slot) || !player.mayBuild()) return ItemInteractionResult.FAIL;
        ItemStack held = player.getItemInHand(hand);
        if (!host().activatedBy(slot, held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        placer = player.getGameProfile().getName();
        started = false;
        ItemStack rest = items.insertItem(slot, held, false);
        placer = null;
        if (started && player instanceof ServerPlayer serverPlayer) HatAdvancements.started(serverPlayer);
        started = false;
        if (rest == held) return ItemInteractionResult.FAIL;
        if (held.is(ModItems.DUMMY_HEAD.get()) && player instanceof ServerPlayer serverPlayer)
            HatAdvancements.dummied(serverPlayer);
        player.setItemInHand(hand, rest);
        return ItemInteractionResult.SUCCESS;
    }

    private void changed(int slot) {
        if (!(level instanceof ServerLevel server)) return;
        boolean wasClaimed = anyClaimed();
        for (Site site : sites) {
            if (site.slot() != slot) continue;
            ItemStack stack = site.stack();
            UUID held = Pieces.token(stack, site.bone());
            boolean mounted = site.builds();
            if (site.hat != null && (!mounted || (held == null ? replacing : !site.hat.equals(held)))) unmount(server, site);
            if (site.hat == null && mounted) claim(server, site);
        }
        settleActive(server, wasClaimed);
        sync();
    }

    private void settleActive(ServerLevel server, boolean wasClaimed) {
        boolean claimed = anyClaimed();
        if (claimed == wasClaimed) return;
        setActive(claimed);
        server.playSound(null, worldPosition, claimed ? SuitSound.START.get() : SuitSound.STOP.get(),
                SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    private void claim(ServerLevel server, Site site) {
        ItemStack stack = site.stack();
        Bone bone = site.bone();
        UUID token = Pieces.token(stack, bone);
        if (token != null && (BuildSites.ownedElsewhere(token, server, worldPosition)
                || BuildSites.holds(token, server, worldPosition))) return;
        if (token != null && BuildSites.live(token) == null && !BuildSites.current(server, token, stack, bone)
                && CarriedBuilds.holds(token)) {
            strip(stack, bone);
            token = null;
        }
        boolean reopened = token != null && BuildSites.live(token) == null;
        ServerSubLevel child = token == null ? null : BuildSites.open(server, token);
        if (child == null) {
            reopened = false;
            if (token != null && BuildSites.pending(server, token)) return;
            if (!host().startsBuilds(site.spec)) return;
            token = UUID.randomUUID();
            child = BuildSites.create(server);
            if (child == null) return;
            site.creator = placer;
            started |= placer != null;
        } else {
            site.creator = Pieces.creator(stack, bone);
        }
        site.hat = token;
        site.epoch = reopened ? BuildSites.claim(server, token) : BuildSites.epoch(server, token);
        site.offset = Pieces.offset(stack, bone);
        mount(server, child, site);
        label(child, site);
    }

    private void unmount(ServerLevel server, Site site) {
        UUID token = site.hat;
        site.hat = null;
        site.creator = null;
        ServerSubLevel child = BuildSites.live(token);
        if (child != null) {
            scaffold(server, child, site, false);
            if (BuildSites.hasBuild(child)) {
                BuildSites.close(token);
            } else {
                BuildSites.forget(token);
                Detached.discard(child);
                HatStorage.getOrLoad(server).remove(token);
            }
        }
    }

    private boolean label(ServerSubLevel child, Site site) {
        ItemStack stack = site.stack();
        if (stack.isEmpty() || site.hat == null) return false;
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        boolean unsealed = false;
        boolean upright = Pieces.upright(stack, site.bone());
        if (BuildSites.hasBuild(child)) {
            Pieces.write(data, site.bone(), site.hat, site.epoch, site.creator, site.offset);
            Pieces.writeName(data, site.bone(), child.getName());
        } else {
            Pieces.write(data, site.bone(), null, 0, null, new int[3]);
            if (site.bone().primary()) {
                ItemStack before = stack.copy();
                SuitYourselfApi.each(extension -> extension.stripped(stack));
                unsealed = !ItemStack.isSameItemSameComponents(before, stack);
            }
        }
        CustomData labelled = data.isEmpty() ? null : CustomData.of(data);
        if (labelled == null ? !stack.has(DataComponents.CUSTOM_DATA)
                : labelled.equals(stack.get(DataComponents.CUSTOM_DATA))) return unsealed;
        if (labelled == null) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, labelled);
        if (upright != Pieces.upright(stack, site.bone()) && level instanceof ServerLevel server)
            scaffold(server, child, site, true);
        return true;
    }

    private void mount(ServerLevel server, ServerSubLevel child, Site site) {
        BuildSites.track(site.hat, child, worldPosition, site.index);
        scaffold(server, child, site, true);
        BuildSites.follow(site.hat, child, server, worldPosition, site.index, site.offset);
    }

    private @Nullable ServerSubLevel live(ServerLevel server, Site site) {
        if (site.hat == null || !site.builds()) return null;
        if (BuildSites.ownedElsewhere(site.hat, server, worldPosition)) {
            site.hat = null;
            if (!anyClaimed()) setActive(false);
            return null;
        }
        ServerSubLevel child = BuildSites.live(site.hat);
        if (child != null && child.getLevel() != server) {
            BuildSites.close(site.hat);
            child = null;
        }
        if (child == null) {
            if (BuildSites.holds(site.hat, server, worldPosition)) {
                site.hat = null;
                if (!anyClaimed()) setActive(false);
                return null;
            }
            if (!BuildSites.current(server, site.hat, site.stack(), site.bone()) && CarriedBuilds.holds(site.hat)) {
                strip(site.stack(), site.bone());
                site.hat = null;
                sync();
                return null;
            }
            child = BuildSites.open(server, site.hat);
            if (child == null) {
                if (BuildSites.pending(server, site.hat)) return null;
                site.hat = UUID.randomUUID();
                child = BuildSites.create(server);
                if (child == null) return null;
                site.epoch = 0;
                site.creator = null;
            } else {
                site.epoch = BuildSites.claim(server, site.hat);
                site.creator = Pieces.creator(site.stack(), site.bone());
            }
            mount(server, child, site);
            label(child, site);
            sync();
        } else {
            BuildSites.track(site.hat, child, worldPosition, site.index);
        }
        return child;
    }

    public @Nullable ServerSubLevel release(Player player, Predicate<ServerSubLevel> ready) {
        return release(player, ready, sites.getFirst());
    }

    public @Nullable ServerSubLevel release(Player player, Predicate<ServerSubLevel> ready, Site site) {
        if (!(level instanceof ServerLevel server) || !player.mayBuild()) return null;
        ServerSubLevelContainer container = SubLevelContainer.getContainer(server);
        ServerSubLevel child = live(server, site);
        if (container == null || child == null || !BuildSites.hasMoreThanMount(child)) return null;
        BlockState shafted = unshaft(server, child, site);
        scaffold(server, child, site, false, true);
        if (!BuildSites.hasBlocks(child) || !ready.test(child)
                || shafted != null && !dropAttached(server, child, site)) {
            scaffold(server, child, site, true, true);
            reshaft(server, child, site, shafted);
            return null;
        }
        BuildSites.rememberAnchor(child, BuildSites.dummyOrigin(child, site.bone(), site.offset).offset(-1, -1, -1));
        ServerSubLevel released = BuildSites.releaseToPhysics(site.hat, child, BuildSites.RELEASE_SCALE);
        if (released == null) {
            ServerSubLevel restored = BuildSites.live(site.hat);
            if (restored != null) {
                scaffold(server, restored, site, true, true);
                reshaft(server, restored, site, shafted);
            }
            return null;
        }
        BuildSites.copyAnchor(child, released);
        site.hat = UUID.randomUUID();
        site.epoch = 0;
        site.creator = null;
        site.offset = new int[3];
        ServerSubLevel fresh = BuildSites.create(server);
        if (fresh != null) {
            mount(server, fresh, site);
            reshaft(server, fresh, site, shafted);
            label(fresh, site);
        }
        sync();
        server.playSound(null, worldPosition, SuitSound.STOP.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return released;
    }

    public void place(Player player, int slot, ItemStack stack) {
        labelSlot(slot);
        placer = player.getGameProfile().getName();
        started = false;
        replacing = stack != items.getStackInSlot(slot);
        items.setStackInSlot(slot, stack);
        replacing = false;
        placer = null;
        if (started && player instanceof ServerPlayer serverPlayer) HatAdvancements.started(serverPlayer);
        started = false;
    }

    public ItemInteractionResult exchange(Player player, InteractionHand hand, int slot) {
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        ItemStack held = player.getItemInHand(hand);
        ItemStack previous = items.getStackInSlot(slot);
        boolean single = held.getCount() == 1;
        if (single) player.setItemInHand(hand, ItemStack.EMPTY);
        place(player, slot, single ? held : held.split(1));
        if (previous.isEmpty()) return ItemInteractionResult.SUCCESS;
        collected(player, previous);
        if (single) player.setItemInHand(hand, previous);
        else if (!player.getInventory().add(previous)) player.drop(previous, false);
        server.playSound(null, worldPosition, SuitSound.START.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return ItemInteractionResult.SUCCESS;
    }

    public InteractionResult pickUp(Player player, int slot) {
        if (!(level instanceof ServerLevel)) return InteractionResult.SUCCESS;
        labelSlot(slot);
        ItemStack result = items.extractItem(slot, 1, false);
        collected(player, result);
        if (!player.getInventory().add(result)) player.drop(result, false);
        return InteractionResult.SUCCESS;
    }

    public void labelSlot(int slot) {
        if (!(level instanceof ServerLevel)) return;
        for (Site site : sites) {
            ServerSubLevel child = site.slot() != slot || site.hat == null ? null : BuildSites.live(site.hat);
            if (child != null) label(child, site);
        }
    }

    public void collected(Player player, ItemStack stack) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer holder) commit(server, stack, holder);
    }

    public InteractionResult take(Player player) {
        return take(player, -1);
    }

    public InteractionResult take(Player player, int slot) {
        if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
        if (slot < 0) {
            for (int i = 0; i < items.getSlots() && slot < 0; i++) if (!items.getStackInSlot(i).isEmpty()) slot = i;
        }
        if (slot < 0 || items.getStackInSlot(slot).isEmpty() || !player.mayBuild()) return InteractionResult.PASS;
        ItemStack result = items.extractItem(slot, 1, false);
        if (!player.getInventory().add(result)) player.drop(result, false);
        commit(server, result, player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
        return InteractionResult.SUCCESS;
    }

    public boolean mountHardPoint(Player player, InteractionHand hand, Site site) {
        if (!(level instanceof ServerLevel server) || !player.mayBuild()) return false;
        labelSlot(site.slot());
        ItemStack held = player.getItemInHand(hand);
        ItemStack stack = site.stack();
        if (!(held.getItem() instanceof HardPointItem) || stack.isEmpty() || Pieces.mounted(stack, site.bone()))
            return false;
        ItemStack edited = stack.copy();
        if (!Pieces.mount(edited, site.bone(), held.copyWithCount(1))) return false;
        if (!player.hasInfiniteMaterials() || hasHat(held)) held.shrink(1);
        placer = player.getGameProfile().getName();
        started = false;
        items.setStackInSlot(site.slot(), edited);
        placer = null;
        if (started && player instanceof ServerPlayer serverPlayer) HatAdvancements.started(serverPlayer);
        started = false;
        commit(server, items.getStackInSlot(site.slot()), player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
        server.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_ADD_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    public boolean removeHardPoint(Player player, Site site) {
        if (!(level instanceof ServerLevel server) || !player.mayBuild()) return false;
        ItemStack stack = site.stack();
        if (!site.bone().spot() || !Pieces.mounted(stack, site.bone())) return false;
        ServerSubLevel child = site.hat == null ? null : BuildSites.live(site.hat);
        if (child != null) label(child, site);
        ItemStack edited = site.stack().copy();
        ItemStack hardPoint = Pieces.unmount(edited, site.bone());
        if (hardPoint.isEmpty()) return false;
        items.setStackInSlot(site.slot(), edited);
        if (!player.getInventory().add(hardPoint)) player.drop(hardPoint, false);
        commit(server, hardPoint, player instanceof ServerPlayer serverPlayer ? serverPlayer : null);
        server.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    private static void commit(ServerLevel server, ItemStack result, @Nullable ServerPlayer holder) {
        PieceKind kind = PieceKind.of(result);
        List<Bone> bones = kind == null ? List.of(Bone.HEAD) : kind.bones();
        for (Bone bone : bones) {
            UUID token = Pieces.token(result, bone);
            if (token == null) continue;
            ServerLevel stored = BuildSites.storedIn(server, token);
            if (stored != null) HatStorage.getOrLoad(stored).remember(token, result, server.registryAccess());
        }
        HatStorage.getOrLoad(server).commitCapture(server, holder);
    }

    public static void tick(Level level, BlockPos pos, BlockState state, BuildHostBlockEntity host) {
        host.tick();
        if (!(level instanceof ServerLevel server)) return;
        host.serverTick();
        for (Site site : host.sites) host.tickSite(server, pos, site);
    }

    private void tickSite(ServerLevel server, BlockPos pos, Site site) {
        if (site.hat == null && site.builds()) {
            boolean was = anyClaimed();
            claim(server, site);
            settleActive(server, was);
        } else if (site.hat != null && !site.builds()) {
            boolean was = anyClaimed();
            unmount(server, site);
            settleActive(server, was);
        }
        ServerSubLevel child = live(server, site);
        if (child == null) return;
        BuildSites.follow(site.hat, child, server, pos, site.index, site.offset);
        BuildSites.settleHosting(site.hat);
        child = BuildSites.live(site.hat);
        if (child == null) return;
        BuildSites.prune(server, site.hat, child);
        if (label(child, site)) sync();
        if ((server.getGameTime() + pos.asLong() + site.index) % SAVE_TICKS == 0) BuildSites.save(site.hat);
    }

    public static void clientTick(Level level, BlockPos pos, BlockState state, BuildHostBlockEntity host) {
        host.tick();
        host.animate();
        for (Site site : host.sites) {
            if (site.hat != null && !site.stack().isEmpty() && BuildMirrors.current(site.hat, site.epoch))
                BuildMirrors.stand(site.hat, level, pos, site.index, site.offset);
        }
    }

    public void moved() {
        if (level instanceof ServerLevel server) for (Site site : sites) live(server, site);
    }

    public void removeChild() {
        if (!(level instanceof ServerLevel server)) return;
        for (int slot = 0; slot < items.getSlots(); slot++) {
            if (items.getStackInSlot(slot).isEmpty()) continue;
            ItemStack dropped = items.extractItem(slot, 1, false);
            Containers.dropItemStack(server, worldPosition.getX() + 0.5,
                    worldPosition.getY() + 0.5, worldPosition.getZ() + 0.5, dropped);
            commit(server, dropped, null);
        }
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        if (level instanceof ServerLevel) for (Site site : sites) if (site.hat != null) BuildSites.unload(site.hat);
    }

    protected void sync() {
        if (level instanceof ServerLevel && getHat() != null) stamp(getActivator());
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        write(tag, registries, false);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        read(tag, registries, false);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        write(tag, registries, true);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        read(tag, registries, true);
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet,
                             HolderLookup.Provider registries) {
        read(packet.getTag(), registries, true);
    }

    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        if (clientPacket) tag.putBoolean("Active", !getActivator().isEmpty());
        Site first = sites.getFirst();
        writeSite(tag, first);
        if (!getActivator().isEmpty()) tag.put("Headwear", getActivator().save(registries));
        if (sites.size() > 1) {
            ListTag extra = new ListTag();
            for (Site site : sites.subList(1, sites.size())) {
                CompoundTag entry = new CompoundTag();
                entry.putInt("Index", site.index);
                writeSite(entry, site);
                extra.add(entry);
            }
            tag.put("Sites", extra);
        }
        if (items.getSlots() > 1) {
            ListTag stacks = new ListTag();
            for (int slot = 1; slot < items.getSlots(); slot++) {
                ItemStack stack = items.getStackInSlot(slot);
                if (stack.isEmpty()) continue;
                CompoundTag entry = new CompoundTag();
                entry.putInt("Slot", slot);
                entry.put("Item", stack.save(registries));
                stacks.add(entry);
            }
            tag.put("Items", stacks);
        }
    }

    private static void writeSite(CompoundTag tag, Site site) {
        if (site.hat != null) tag.putUUID("Hat", site.hat);
        int[] offset = site.offset;
        if (offset[0] != 0 || offset[1] != 0 || offset[2] != 0) tag.putIntArray("Offset", offset);
        if (site.creator != null) tag.putString("Creator", site.creator);
        if (site.epoch != 0) tag.putInt("Epoch", site.epoch);
    }

    private static void readSite(CompoundTag tag, Site site) {
        site.hat = tag.hasUUID("Hat") ? tag.getUUID("Hat") : null;
        int[] saved = tag.getIntArray("Offset");
        site.offset = saved.length == 3 ? saved : new int[3];
        site.creator = tag.contains("Creator") ? tag.getString("Creator") : null;
        site.epoch = tag.getInt("Epoch");
    }

    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        readSite(tag, sites.getFirst());
        for (Site site : sites.subList(1, sites.size())) readSite(new CompoundTag(), site);
        for (Tag entry : tag.getList("Sites", Tag.TAG_COMPOUND)) {
            Site site = site(((CompoundTag) entry).getInt("Index"));
            if (site != null && site.index > 0) readSite((CompoundTag) entry, site);
        }
        items.setStackInSlot(0, tag.contains("Headwear", Tag.TAG_COMPOUND)
                ? ItemStack.parseOptional(registries, tag.getCompound("Headwear")) : ItemStack.EMPTY);
        if (items.getSlots() > 1) {
            ItemStack[] loaded = new ItemStack[items.getSlots()];
            for (Tag entry : tag.getList("Items", Tag.TAG_COMPOUND)) {
                int slot = ((CompoundTag) entry).getInt("Slot");
                if (slot > 0 && slot < loaded.length)
                    loaded[slot] = ItemStack.parseOptional(registries, ((CompoundTag) entry).getCompound("Item"));
            }
            for (int slot = 1; slot < loaded.length; slot++)
                items.setStackInSlot(slot, loaded[slot] == null ? ItemStack.EMPTY : loaded[slot]);
        }
    }
}
