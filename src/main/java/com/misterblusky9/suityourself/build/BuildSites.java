package com.misterblusky9.suityourself.build;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.AbstractSkullBlock;
import com.misterblusky9.suityourself.api.SuitYourselfApi;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.suityourself.network.BuildMirrorPayload;
import com.misterblusky9.suityourself.network.BuildRiderPosesPayload;
import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.PhysicsBodies;
import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.pym.api.Relinks;
import com.misterblusky9.pym.api.Rules;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.ServerSubLevelContainer;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.storage.SubLevelOccupancySavedData;
import com.misterblusky9.pym.api.PlotEntities;
import com.misterblusky9.pym.api.Plots;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.companion.math.Pose3dc;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class BuildSites {
    private static final double GRID_WIDTH = 16.0 * 8.0;
    private static final HeadwearFit SKULL_CAP = new HeadwearFit(8.0, 0.0);
    private static final HeadwearFit DRAGON = new HeadwearFit(14.25, 3.113125, -1.78125);
    private static final HeadwearFit SKULL = new HeadwearFit(9.5, 0.75);
    private static final HeadwearFit HELMET = new HeadwearFit(10.0, 0.0);
    public static final double RELEASE_SCALE = 1.0 / 16.0;
    public static final double SUIT_SCALE = 10.0 / GRID_WIDTH;
    private static final String OFFSET = "suityourself_hat_offset";
    private static final String ANCHOR = "suityourself:hat_anchor";
    private static final String CHILDREN = "children";
    static final String LINKED = "linked";
    public static final String MIRROR_EPOCH = "epoch";

    private record Site(ServerSubLevel hat, BlockPos host, int index) {}

    private static final Map<UUID, Site> SITES = new HashMap<>();
    private static final Set<UUID> UNLOADING = new HashSet<>();
    private static final Map<UUID, BuildGlide> GLIDES = new HashMap<>();
    private static final Map<UUID, Long> CLAIMED = new HashMap<>();
    private static final long CLAIM_GRACE_TICKS = 40L;
    private static final Map<UUID, Set<UUID>> PUBLISHED = new HashMap<>();
    private static final Map<UUID, Long> RETRY = new HashMap<>();
    private static final Set<UUID> SPLIT = new HashSet<>();
    private static final int RETRY_TICKS = 100;
    private record Clone(List<UUID> tokens, long at) {}
    private static final Map<UUID, Clone> CLONES = new HashMap<>();
    private static final long CLONE_TICKS = 1200L;

    static void replaced(ServerSubLevel before, ServerSubLevel after) {
        SITES.replaceAll((token, site) -> site.hat() == before ? new Site(after, site.host(), site.index()) : site);
    }

    public static void settleHosting(UUID token) {
        ServerSubLevel hat = live(token);
        if (hat == null) return;
        boolean build = hasBuild(hat);
        if (Hosted.isRoot(hat)) {
            if (!build) {
                Hosted.unhost(hat);
                return;
            }
            List<UUID> split = new ArrayList<>();
            for (ServerSubLevel part : Hosted.takeBroken(hat)) {
                if (Detached.fragmented(part)) split.add(part.getUniqueId());
            }
            if (split.isEmpty() || fold(hat) == null) return;
            for (UUID id : split) {
                ServerSubLevel part = Detached.find(id);
                if (part != null) Detached.broke(part);
            }
            SPLIT.add(token);
            return;
        }
        if (build) tryHost(token, hat);
    }

    public static @Nullable ServerSubLevel unfold(ServerSubLevel part) {
        ServerSubLevel root = Hosted.rootOf(part);
        if (root == null) return part;
        UUID id = part.getUniqueId();
        return fold(root) == null ? null : Detached.find(id);
    }

    private static @Nullable ServerSubLevel fold(ServerSubLevel root) {
        UUID token = token(root);
        BuildHostBlockEntity.Site site = siteOf(root);
        if (site == null) return null;
        BuildHostBlockEntity host = site.host();
        ServerSubLevel folded = Hosted.unhost(root);
        if (folded == null) return null;
        track(token, folded, host.getBlockPos(), site.index());
        follow(token, folded, folded.getLevel(), host.getBlockPos(), site.index(), site.offset());
        for (ServerSubLevel child : Detached.children(folded)) {
            child.logicalPose().set(Detached.compose(folded.logicalPose(), Detached.relative(child)));
            child.updateLastPose();
        }
        return folded;
    }

    public static void wake(ServerLevel level, BlockPos pos) {
        UUID token = token(Sable.HELPER.getContaining(level, pos));
        ServerSubLevel hat = token == null ? null : live(token);
        if (hat == null || Hosted.isRoot(hat) || siteOf(hat) == null) return;
        RETRY.remove(token);
        tryHost(token, hat);
    }

    static void tryHost(UUID token, ServerSubLevel hat) {
        long now = hat.getLevel().getGameTime();
        if (RETRY.getOrDefault(token, 0L) > now) return;
        if (SPLIT.remove(token)) prune(hat.getLevel(), token, hat);
        if (Hosted.host(hat) == null) RETRY.put(token, now + RETRY_TICKS);
        else SuitYourselfApi.each(extension -> extension.hosted(token));
    }

    public static @Nullable ServerSubLevel live(UUID token) {
        Site site = SITES.get(token);
        return site == null || site.hat().isRemoved() ? null : site.hat();
    }

    public static @Nullable ServerSubLevel open(ServerLevel level, UUID token) {
        ServerSubLevel live = live(token);
        if (live != null) return live.getLevel() == level ? live : null;
        CarriedBuilds.close(token);
        return load(level, token, true);
    }

    public static int epoch(ServerLevel level, UUID token) {
        ServerLevel from = storedIn(level, token);
        return from == null ? 0 : HatStorage.getOrLoad(from).epoch(token);
    }

    public static boolean current(ServerLevel level, UUID token, ItemStack stack) {
        return current(level, token, stack, Bone.HEAD);
    }

    public static boolean current(ServerLevel level, UUID token, ItemStack stack, Bone bone) {
        int held = Pieces.epoch(stack, bone);
        int stored = epoch(level, token);
        if (held == stored) return true;
        Long claimed = CLAIMED.get(token);
        long age = claimed == null ? -1L : level.getGameTime() - claimed;
        return held == stored - 1 && age >= 0L && age < CLAIM_GRACE_TICKS;
    }

    public static boolean settle(ServerLevel level, UUID token, ItemStack stack) {
        return settle(level, token, stack, Bone.HEAD);
    }

    public static boolean settle(ServerLevel level, UUID token, ItemStack stack, Bone bone) {
        if (!current(level, token, stack, bone)) return false;
        int stored = epoch(level, token);
        if (Pieces.epoch(stack, bone) != stored) Pieces.stampEpoch(stack, bone, stored);
        return true;
    }

    public static int claim(ServerLevel level, UUID token) {
        ServerLevel from = storedIn(level, token);
        if (from == null) return 0;
        CLAIMED.put(token, level.getGameTime());
        return HatStorage.getOrLoad(from).claim(token);
    }

    public static @Nullable ServerSubLevel load(ServerLevel level, UUID token) {
        return load(level, token, false);
    }

    private static @Nullable ServerSubLevel load(ServerLevel level, UUID token, boolean riders) {
        ServerLevel from = storedIn(level, token);
        if (from == null) return null;
        HatStorage storage = HatStorage.getOrLoad(from);
        CompoundTag saved = storage.getCopy(token);
        if (saved == null || !saved.hasUUID("uuid")) return null;
        Opened opened = new Opened(level, from);
        stamp(from, saved);
        ServerSubLevel hat = opened.open(saved, saved.getCompound("plot"));
        SuitYourselfApi.each(extension -> extension.restore(hat, saved));
        if (hat != null && riders) {
            for (Tag entry : saved.getList(CHILDREN, Tag.TAG_COMPOUND)) {
                CompoundTag rider = (CompoundTag) entry;
                stamp(from, rider);
                ServerSubLevel child = opened.open(rider, rider.getCompound("plot"));
                if (child == null) {
                    opened.undo();
                    return null;
                }
                Detached.attach(child, hat, Detached.loadPose(rider.getCompound("relative")));
                Pose3d link = Detached.relative(child);
                if (link != null) rider.put("relative", Detached.savePose(link));
                Detached.rules(child, Rules.EDITABLE);
            }
            opened.relink();
            opened.relinked(saved);
        } else if (hat != null && from != level) {
            moveRiders(from, level, saved);
        }
        if (hat != null && from != level) {
            storage.remove(token);
            HatStorage.getOrLoad(level).put(token, saved);
        }
        return hat;
    }

    private static void moveRiders(ServerLevel from, ServerLevel level, CompoundTag saved) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return;
        for (Tag entry : saved.getList(CHILDREN, Tag.TAG_COMPOUND)) {
            CompoundTag rider = (CompoundTag) entry;
            CompoundTag plot = rider.getCompound("plot");
            int x = plot.getInt("plot_x");
            int z = plot.getInt("plot_z");
            int[] slot = Plots.free(container, x, z);
            if (slot == null) continue;
            stamp(from, rider);
            CompoundTag old = plot.copy();
            Plots.rebase(plot, from, level, slot[0], slot[1]);
            reserve(level, slot[0], slot[1]);
            release(from, old);
        }
    }

    public static @Nullable ItemStack duplicate(ServerLevel level, ItemStack source) {
        List<Bone> bones = Pieces.built(source);
        if (bones.isEmpty()) return null;
        for (Bone bone : bones) if (!current(level, Pieces.token(source, bone), source, bone)) return null;
        ItemStack result = source.copyWithCount(1);
        List<UUID> made = new ArrayList<>();
        for (Bone bone : bones) {
            UUID fresh = copyBuild(level, Pieces.token(source, bone));
            if (fresh == null) {
                for (UUID clone : made) discardOne(level, clone);
                return null;
            }
            made.add(fresh);
            Pieces.retoken(result, bone, fresh, epoch(level, fresh));
        }
        for (UUID clone : made) {
            ServerLevel stored = storedIn(level, clone);
            if (stored != null) HatStorage.getOrLoad(stored).remember(clone, result, level.registryAccess());
        }
        long now = level.getGameTime();
        CLONES.values().removeIf(clone -> now - clone.at() > CLONE_TICKS || now < clone.at());
        CLONES.put(Pieces.lead(result), new Clone(List.copyOf(made), now));
        return result;
    }

    private static @Nullable UUID copyBuild(ServerLevel level, UUID token) {
        save(token);
        CarriedBuilds.flush(token);
        ServerLevel from = storedIn(level, token);
        if (from == null) return null;
        HatStorage storage = HatStorage.getOrLoad(from);
        CompoundTag copy = storage.getCopy(token);
        if (copy == null) return null;
        stamp(from, copy);
        if (!copyPlot(from, copy.getCompound("plot"))) return null;
        copy.putUUID("uuid", UUID.randomUUID());
        for (Tag entry : copy.getList(CHILDREN, Tag.TAG_COMPOUND)) {
            CompoundTag rider = (CompoundTag) entry;
            stamp(from, rider);
            if (!copyPlot(from, rider.getCompound("plot"))) return null;
            rider.putUUID("uuid", UUID.randomUUID());
        }
        UUID fresh = UUID.randomUUID();
        storage.put(fresh, copy);
        return fresh;
    }

    private static boolean copyPlot(ServerLevel level, CompoundTag plot) {
        int x = plot.getInt("plot_x");
        int z = plot.getInt("plot_z");
        if (!relocate(level, plot)) return false;
        PlotEntities.copy(level, x, z, plot);
        return true;
    }

    private static boolean relocate(ServerLevel level, CompoundTag plot) {
        int[] slot = reserveFreePlot(level);
        if (slot == null) return false;
        Plots.rebase(plot, level, level, slot[0], slot[1]);
        return true;
    }

    public static int[] reserveFreePlot(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        int[] slot = container == null ? null : Plots.free(container, -1, -1);
        if (slot == null) return null;
        container.getOccupancy().set(container.getIndex(slot[0], slot[1]));
        SubLevelOccupancySavedData.getOrLoad(level).setDirty();
        return slot;
    }

    public static void discardClone(ServerLevel level, UUID token) {
        Clone clone = CLONES.remove(token);
        if (clone == null) {
            discardOne(level, token);
            return;
        }
        for (UUID part : clone.tokens()) discardOne(level, part);
    }

    private static void discardOne(ServerLevel level, UUID token) {
        ServerLevel from = storedIn(level, token);
        if (from == null || live(token) != null || CarriedBuilds.holds(token)) return;
        HatStorage storage = HatStorage.getOrLoad(from);
        CompoundTag saved = storage.peek(token);
        if (saved == null) return;
        discardPlot(from, saved.getCompound("plot"));
        for (Tag entry : saved.getList(CHILDREN, Tag.TAG_COMPOUND)) discardPlot(from, ((CompoundTag) entry).getCompound("plot"));
        storage.remove(token);
    }

    private static void discardPlot(ServerLevel level, CompoundTag plot) {
        PlotEntities.clear(level, plot);
        release(level, plot);
    }

    public static void release(ServerLevel level, CompoundTag plot) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        int x = plot.getInt("plot_x");
        int z = plot.getInt("plot_z");
        if (container == null || !Plots.inBounds(container, x, z) || container.getSubLevel(x, z) != null) return;
        container.getOccupancy().clear(container.getIndex(x, z));
        SubLevelOccupancySavedData.getOrLoad(level).setDirty();
    }

    public static void keepReserved(ServerLevel level, @Nullable CompoundTag held, @Nullable ServerLevel source,
                                    int sourceX, int sourceZ) {
        if (held != null && level == source && held.getInt("plot_x") == sourceX && held.getInt("plot_z") == sourceZ)
            return;
        if (held != null) release(level, held);
        if (source != null) reserve(source, sourceX, sourceZ);
    }

    private static void reserve(ServerLevel level, int x, int z) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null || !Plots.inBounds(container, x, z)) return;
        int index = container.getIndex(x, z);
        if (container.getOccupancy().get(index)) return;
        container.getOccupancy().set(index);
        SubLevelOccupancySavedData.getOrLoad(level).setDirty();
    }

    public static void onServerStarted(ServerStartedEvent event) {
        for (ServerLevel level : event.getServer().getAllLevels()) separateSharedPlots(level);
    }

    private static void separateSharedPlots(ServerLevel level) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container == null) return;
        HatStorage storage = HatStorage.getOrLoad(level);
        List<UUID> tokens = new ArrayList<>(storage.tokens());
        tokens.sort(Comparator.<UUID>comparingLong(storage::modified).thenComparing(UUID::toString));
        Map<Long, UUID> claimed = new HashMap<>();
        for (UUID token : tokens) {
            CompoundTag saved = storage.peek(token);
            List<CompoundTag> plots = new ArrayList<>();
            plots.add(saved.getCompound("plot"));
            for (Tag entry : saved.getList(CHILDREN, Tag.TAG_COMPOUND)) plots.add(((CompoundTag) entry).getCompound("plot"));
            List<Integer> shared = new ArrayList<>();
            for (int i = 0; i < plots.size(); i++) {
                long key = ChunkPos.asLong(plots.get(i).getInt("plot_x"), plots.get(i).getInt("plot_z"));
                UUID owner = claimed.get(key);
                if (owner == null) claimed.put(key, token);
                else if (!owner.equals(token)) shared.add(i);
            }
            if (shared.isEmpty()) continue;
            storage.edit(token, tag -> {
                List<CompoundTag> parts = new ArrayList<>();
                parts.add(tag);
                for (Tag entry : tag.getList(CHILDREN, Tag.TAG_COMPOUND)) parts.add((CompoundTag) entry);
                List<CompoundTag> live = new ArrayList<>();
                for (CompoundTag part : parts) live.add(part.getCompound("plot"));
                for (int i : shared) {
                    stamp(level, parts.get(i));
                    int fromX = live.get(i).getInt("plot_x");
                    int fromZ = live.get(i).getInt("plot_z");
                    if (!relocate(level, live.get(i))) {
                        Sable.LOGGER.error("No free plot to separate stored hat {} from plot {}, {}", token, fromX, fromZ);
                        continue;
                    }
                    claimed.put(ChunkPos.asLong(live.get(i).getInt("plot_x"), live.get(i).getInt("plot_z")), token);
                    Sable.LOGGER.warn("Moved stored hat {} off shared plot {}, {} to {}, {}", token, fromX, fromZ,
                            live.get(i).getInt("plot_x"), live.get(i).getInt("plot_z"));
                }
            });
        }
    }

    public static boolean pending(ServerLevel level, UUID token) {
        ServerLevel from = storedIn(level, token);
        return from != null;
    }

    public static boolean ownedElsewhere(UUID token, ServerLevel level, BlockPos host) {
        Site site = SITES.get(token);
        if (site == null || site.hat().isRemoved()) return false;
        ServerLevel hatLevel = site.hat().getLevel();
        if (hatLevel == level && site.host().equals(host)) return false;
        return hatLevel.isLoaded(site.host()) && hatLevel.getBlockEntity(site.host()) instanceof BuildHostBlockEntity owner
                && owner.siteFor(token) != null;
    }

    public static boolean holds(UUID token, ServerLevel level, BlockPos host) {
        if (!(Sable.HELPER.getContaining(level, host) instanceof ServerSubLevel inside)) return false;
        ServerSubLevel live = live(token);
        UUID id = live != null ? live.getUniqueId() : storedId(level, token);
        for (ServerSubLevel above = inside; above != null; above = Detached.parent(above)) {
            if (above.getUniqueId().equals(id)) return true;
        }
        ServerSubLevel root = Hosted.rootOf(inside);
        return root != null && root.getUniqueId().equals(id);
    }

    private static @Nullable UUID storedId(ServerLevel level, UUID token) {
        ServerLevel from = storedIn(level, token);
        CompoundTag saved = from == null ? null : HatStorage.getOrLoad(from).getCopy(token);
        return saved != null && saved.hasUUID("uuid") ? saved.getUUID("uuid") : null;
    }

    public static @Nullable ServerLevel storedIn(ServerLevel level, UUID token) {
        if (HatStorage.getOrLoad(level).contains(token)) return level;
        for (ServerLevel other : level.getServer().getAllLevels()) {
            if (HatStorage.getOrLoad(other).contains(token)) return other;
        }
        return null;
    }

    public static @Nullable ServerSubLevel create(ServerLevel level) {
        return Detached.create(level, UUID.randomUUID());
    }

    public static void track(UUID token, ServerSubLevel hat, BlockPos host) {
        track(token, hat, host, 0);
    }

    public static void track(UUID token, ServerSubLevel hat, BlockPos host, int index) {
        UNLOADING.remove(token);
        SITES.put(token, new Site(hat, host, index));
        Detached.rules(hat, Rules.EDITABLE);
    }

    public static void save(UUID token) {
        ServerSubLevel hat = live(token);
        if (hat == null) return;
        HatStorage storage = HatStorage.getOrLoad(hat.getLevel());
        if (!storage.edit(token, saved -> {
            saved.put("plot", hat.getPlot().save());
            Detached.storeName(saved, hat);
            saved.remove(LINKED);
            saved.put(CHILDREN, riders(hat, false));
            SuitYourselfApi.each(extension -> extension.store(saved, hat));
        })) {
            CompoundTag saved = payload(hat);
            saved.put(CHILDREN, riders(hat, false));
            SuitYourselfApi.each(extension -> extension.store(saved, hat));
            storage.put(token, saved);
        }
        BuildHostBlockEntity.Site site = siteOf(hat);
        if (site != null && token.equals(Pieces.token(site.stack(), site.bone())))
            storage.remember(token, site.stack(), hat.getLevel().registryAccess());
    }

    public static CompoundTag payload(ServerSubLevel hat) {
        return Detached.payload(hat);
    }

    private static ListTag riders(ServerSubLevel hat, boolean mirror) {
        ListTag list = new ListTag();
        for (ServerSubLevel child : Detached.children(hat)) {
            Pose3d relative = Detached.relative(child);
            if (relative == null) continue;
            CompoundTag rider = new CompoundTag();
            rider.putUUID("uuid", child.getUniqueId());
            rider.put("plot", mirror ? Detached.mirrorPlot(child) : child.getPlot().save());
            Detached.storeName(rider, child);
            rider.put("relative", Detached.savePose(relative));
            list.add(rider);
        }
        for (ServerSubLevel member : Hosted.members(hat)) {
            CompoundTag rider = new CompoundTag();
            rider.putUUID("uuid", member.getUniqueId());
            rider.put("plot", mirror ? Detached.mirrorPlot(member) : member.getPlot().save());
            Detached.storeName(rider, member);
            rider.put("relative", Detached.savePose(Hosted.relative(hat, member)));
            list.add(rider);
        }
        return list;
    }

    static boolean openRiders(ServerLevel level, UUID token, ServerSubLevel hat) {
        ServerLevel from = storedIn(level, token);
        CompoundTag saved = from == null ? null : HatStorage.getOrLoad(from).peek(token);
        if (saved == null) return true;
        Opened opened = new Opened(level, from);
        opened.adopt(saved, hat);
        for (Tag entry : saved.getList(CHILDREN, Tag.TAG_COMPOUND)) {
            CompoundTag rider = (CompoundTag) entry;
            ServerSubLevel child = opened.open(rider, rider.getCompound("plot").copy());
            if (child == null) {
                opened.undo();
                return false;
            }
            Detached.attach(child, hat, Detached.loadPose(rider.getCompound("relative")));
            Detached.rules(child, Rules.EDITABLE);
        }
        opened.relink();
        opened.relinked(saved);
        return true;
    }

    public static void stamp(ServerLevel level, CompoundTag part) {
        if (part.contains(LINKED, Tag.TAG_COMPOUND) || !part.hasUUID("uuid")) return;
        BlockPos corner = Plots.corner(level, part.getCompound("plot"));
        if (corner == null) return;
        CompoundTag linked = new CompoundTag();
        linked.putUUID("uuid", part.getUUID("uuid"));
        linked.putInt("x", corner.getX());
        linked.putInt("z", corner.getZ());
        part.put(LINKED, linked);
    }

    private record Link(UUID id, BlockPos corner) {
        static @Nullable Link of(ServerLevel level, CompoundTag part) {
            CompoundTag linked = part.getCompound(LINKED);
            if (linked.hasUUID("uuid"))
                return new Link(linked.getUUID("uuid"), new BlockPos(linked.getInt("x"), 0, linked.getInt("z")));
            BlockPos corner = Plots.corner(level, part.getCompound("plot"));
            return corner == null || !part.hasUUID("uuid") ? null : new Link(part.getUUID("uuid"), corner);
        }
    }

    private static final class Opened {
        private final ServerLevel level;
        private final ServerLevel from;
        private final List<ServerSubLevel> parts = new ArrayList<>();
        private final List<int[]> homes = new ArrayList<>();
        private final List<CompoundTag> plots = new ArrayList<>();

        Opened(ServerLevel level, ServerLevel from) {
            this.level = level;
            this.from = from;
        }

        private final List<ServerSubLevel> linked = new ArrayList<>();
        private final Map<UUID, Relinks.Target> moved = new HashMap<>();
        private final Map<UUID, ServerSubLevel> known = new HashMap<>();

        void adopt(CompoundTag saved, ServerSubLevel part) {
            track(Link.of(from, saved), part);
        }

        private void track(@Nullable Link link, ServerSubLevel part) {
            linked.add(part);
            BlockPos corner = Plots.corner(part);
            if (link == null || corner == null) return;
            known.put(link.id(), part);
            moved.put(link.id(), new Relinks.Target(part.getUniqueId(), corner.subtract(link.corner())));
        }

        void relink() {
            Relinks.relink(linked, moved);
        }

        void relinked(CompoundTag saved) {
            SuitYourselfApi.each(extension -> extension.relinked(level, saved, known));
        }

        @Nullable ServerSubLevel open(CompoundTag saved, CompoundTag plot) {
            Link link = Link.of(from, saved);
            int[] home = {plot.getInt("plot_x"), plot.getInt("plot_z")};
            ServerSubLevel part = Detached.open(level, saved.getUUID("uuid"), plot, from);
            if (part == null) return null;
            Detached.restoreName(saved, part);
            track(link, part);
            parts.add(part);
            homes.add(home);
            plots.add(plot);
            return part;
        }

        void undo() {
            for (int i = parts.size() - 1; i >= 0; i--) {
                ServerSubLevel part = parts.get(i);
                Detached.detach(part);
                int[] home = homes.get(i);
                boolean moved = level != from || plots.get(i).getInt("plot_x") != home[0]
                        || plots.get(i).getInt("plot_z") != home[1];
                if (moved) {
                    Detached.discard(part);
                    reserve(from, home[0], home[1]);
                } else {
                    Detached.close(part);
                }
            }
            parts.clear();
        }
    }

    static void storeRiders(CompoundTag saved, ServerSubLevel hat) {
        saved.put(CHILDREN, riders(hat, false));
    }

    static void publishHosted(UUID token, ServerSubLevel hat, Set<UUID> known) {
        List<ServerSubLevel> members = Hosted.members(hat);
        Set<UUID> ids = new HashSet<>();
        CompoundTag poses = new CompoundTag();
        for (ServerSubLevel member : members) {
            ids.add(member.getUniqueId());
            poses.put(member.getUniqueId().toString(), Detached.savePose(Hosted.relative(hat, member)));
        }
        boolean changed = !ids.equals(known);
        if (changed) {
            known.clear();
            known.addAll(ids);
        }
        changed |= SuitYourselfApi.any(extension -> extension.publish(token, hat));
        if (changed) announce(token, hat);
        if (members.isEmpty()) return;
        BuildRiderPosesPayload payload = new BuildRiderPosesPayload(token, hat.getLevel().getGameTime(), poses);
        for (UUID id : hat.getTrackingPlayers()) {
            if (hat.getLevel().getPlayerByUUID(id) instanceof ServerPlayer viewer)
                PacketDistributor.sendToPlayer(viewer, payload);
        }
    }

    public static void close(UUID token) {
        SuitYourselfApi.each(extension -> extension.forget(token));
        UNLOADING.remove(token);
        PUBLISHED.remove(token);
        RETRY.remove(token);
        SPLIT.remove(token);
        ServerSubLevel live = live(token);
        if (live != null) CarriedBuilds.unseat(live);
        if (live != null && Hosted.isRoot(live)) live = Hosted.unhost(live);
        if (live != null) {
            disassemble(live);
            for (ServerSubLevel child : Detached.children(live)) disassemble(child);
        }
        save(token);
        Site site = SITES.remove(token);
        if (site == null) return;
        SuitYourselfApi.each(extension -> extension.closing(site.hat()));
        for (ServerSubLevel child : Detached.children(site.hat())) Detached.close(child);
        Detached.close(site.hat());
    }

    public static void disassemble(ServerSubLevel build) {
        SuitYourselfApi.each(extension -> extension.disassemble(build));
    }

    public static boolean mount(ServerSubLevel target, Set<UUID> riders, UUID smallId, Quaterniondc weldOrientation,
                                Vector3dc smallAnchor, Vector3dc targetAnchor) {
        ServerSubLevelContainer container = SubLevelContainer.getContainer(target.getLevel());
        if (container == null) return false;
        ServerSubLevel hosted = Hosted.rootOf(target);
        if (hosted == null || !isAttached(hosted)) return false;
        List<ServerSubLevel> bodies = new ArrayList<>();
        for (UUID id : riders) {
            if (!(container.getSubLevel(id) instanceof ServerSubLevel rider) || !Hosted.adoptable(hosted, rider)) return false;
            bodies.add(rider);
        }
        ServerSubLevel small = container.getSubLevel(smallId) instanceof ServerSubLevel live ? live : null;
        if (small == null || !bodies.contains(small)) return false;
        Pose3d frame = new Pose3d(hosted.logicalPose());
        Pose3d loose = new Pose3d(small.logicalPose());
        snap(small, target, weldOrientation, smallAnchor, targetAnchor, bodies);
        long now = target.getLevel().getGameTime();
        BuildGlide glide = BuildGlide.between(frame, loose, small.logicalPose(), smallAnchor, now);
        GLIDES.values().removeIf(old -> !old.runs(now));
        for (ServerSubLevel body : bodies) GLIDES.put(body.getUniqueId(), glide);
        for (ServerSubLevel body : bodies) Hosted.adopt(hosted, body);
        UUID token = token(hosted);
        if (token != null) publishHosted(token, hosted, PUBLISHED.computeIfAbsent(token, ignored -> new HashSet<>()));
        return true;
    }

    private static void snap(ServerSubLevel small, ServerSubLevel target, Quaterniondc weldOrientation,
                             Vector3dc smallAnchor, Vector3dc targetAnchor, List<ServerSubLevel> bodies) {
        Pose3d before = new Pose3d(small.logicalPose());
        Pose3d snapped = new Pose3d(before);
        snapped.orientation().set(new Quaterniond(target.logicalPose().orientation())
                .mul(new Quaterniond(weldOrientation).invert()));
        snapped.position().set(0.0D, 0.0D, 0.0D);
        Vector3d reach = snapped.transformPosition(new Vector3d(smallAnchor));
        snapped.position().set(target.logicalPose().transformPosition(new Vector3d(targetAnchor)))
                .sub(reach);
        for (ServerSubLevel body : bodies) {
            body.logicalPose().set(Detached.compose(snapped, Detached.relative(before, body.logicalPose())));
            body.updateLastPose();
        }
    }

    public static void prune(ServerLevel level, UUID token, ServerSubLevel hat) {
        if (Detached.children(hat).isEmpty()) return;
        if (SuitYourselfApi.any(extension -> extension.prune(level, hat))) announce(token, hat);
    }

    public static void forget(UUID token) {
        PUBLISHED.remove(token);
        RETRY.remove(token);
        SPLIT.remove(token);
        UNLOADING.remove(token);
        SITES.remove(token);
    }

    public static void unload(UUID token) {
        if (SITES.containsKey(token)) UNLOADING.add(token);
    }

    public static void onServerTick(ServerTickEvent.Pre event) {
        if (UNLOADING.isEmpty()) return;
        for (UUID token : List.copyOf(UNLOADING)) close(token);
        UNLOADING.clear();
    }

    public static boolean isAttached(@Nullable SubLevel subLevel) {
        return token(subLevel) != null;
    }

    public static @Nullable UUID token(@Nullable SubLevel subLevel) {
        if (subLevel == null) return null;
        for (Map.Entry<UUID, Site> entry : SITES.entrySet()) {
            if (entry.getValue().hat() == subLevel) return entry.getKey();
        }
        return null;
    }

    public static @Nullable BuildHostBlockEntity hostOf(ServerSubLevel hat) {
        BuildHostBlockEntity.Site site = siteOf(hat);
        return site == null ? null : site.host();
    }

    public static @Nullable BuildHostBlockEntity.Site siteOf(ServerSubLevel hat) {
        UUID token = token(hat);
        if (token == null) return null;
        BlockPos pos = SITES.get(token).host();
        ServerLevel level = hat.getLevel();
        return level.isLoaded(pos) && level.getBlockEntity(pos) instanceof BuildHostBlockEntity host
                ? host.siteFor(token) : null;
    }

    public static @Nullable BuildMirrorPayload mirror(UUID token, ServerPlayer viewer) {
        ServerSubLevel hat = live(token);
        if (hat == null || hat.getLevel() != viewer.serverLevel()) return null;
        hat.getTrackingPlayers().add(viewer.getUUID());
        for (ServerSubLevel child : Detached.children(hat)) child.getTrackingPlayers().add(viewer.getUUID());
        return mirror(token, hat);
    }

    static BuildMirrorPayload mirror(UUID token, ServerSubLevel hat) {
        CompoundTag children;
        if (SITES.containsKey(token) || !Hosted.members(hat).isEmpty()) {
            children = new CompoundTag();
            ListTag riders = riders(hat, true);
            for (Tag entry : riders) {
                CompoundTag rider = (CompoundTag) entry;
                BuildGlide glide = GLIDES.get(rider.getUUID("uuid"));
                if (glide != null && glide.runs(hat.getLevel().getGameTime())) rider.put(BuildGlide.KEY, glide.save());
            }
            children.put(CHILDREN, riders);
        } else {
            children = mirrorChildren(hat.getLevel(), token);
        }
        children.putUUID("uuid", hat.getUniqueId());
        children.putInt(MIRROR_EPOCH, epoch(hat.getLevel(), token));
        SuitYourselfApi.each(extension -> extension.snapshot(children, hat));
        SuitYourselfApi.each(extension -> extension.stamp(children, hat.getUserDataTag()));
        return new BuildMirrorPayload(token, Detached.mirrorPlot(hat), children);
    }

    public static BuildMirrorPayload storedMirror(ServerLevel level, UUID token) {
        ServerLevel stored = storedIn(level, token);
        CompoundTag saved = stored == null ? null : HatStorage.getOrLoad(stored).getCopy(token);
        if (saved == null) return new BuildMirrorPayload(token, new CompoundTag(), new CompoundTag());
        CompoundTag plot = saved.getCompound("plot");
        name(saved);
        CompoundTag children = mirrorChildren(level, token);
        for (Tag entry : children.getList(CHILDREN, Tag.TAG_COMPOUND)) name((CompoundTag) entry);
        if (stored != level) {
            if (!Plots.view(saved.hasUUID("uuid") ? saved.getUUID("uuid") : token, plot, stored, level)) plot = new CompoundTag();
            for (Tag entry : children.getList(CHILDREN, Tag.TAG_COMPOUND)) {
                CompoundTag rider = (CompoundTag) entry;
                Plots.view(rider.getUUID("uuid"), rider.getCompound("plot"), stored, level);
            }
        }
        return new BuildMirrorPayload(token, plot, children);
    }

    private static void name(CompoundTag part) {
        if (part.contains("display_name")) part.getCompound("plot").putString("display_name", part.getString("display_name"));
    }

    public static CompoundTag mirrorChildren(ServerLevel level, UUID token) {
        CompoundTag children = new CompoundTag();
        ServerLevel stored = storedIn(level, token);
        if (stored == null) return children;
        CompoundTag saved = HatStorage.getOrLoad(stored).peek(token);
        if (saved == null) return children;
        if (saved.hasUUID("uuid")) children.putUUID("uuid", saved.getUUID("uuid"));
        children.putInt(MIRROR_EPOCH, HatStorage.getOrLoad(stored).epoch(token));
        children.put(CHILDREN, saved.getList(CHILDREN, Tag.TAG_COMPOUND).copy());
        SuitYourselfApi.each(extension -> extension.stamp(children, saved.getCompound("user_data")));
        return children;
    }

    private static void announce(UUID token, ServerSubLevel hat) {
        BuildMirrorPayload payload = mirror(token, hat);
        for (UUID id : hat.getTrackingPlayers()) {
            if (hat.getLevel().getPlayerByUUID(id) instanceof ServerPlayer viewer)
                PacketDistributor.sendToPlayer(viewer, payload);
        }
    }

    public static boolean hasBuild(ServerSubLevel build) {
        return holds(build, state -> !HatDummyBlock.isMount(state));
    }

    public static boolean hasMoreThanMount(ServerSubLevel build) {
        return holds(build, state -> !HatDummyBlock.isDummy(state));
    }

    private static boolean holds(ServerSubLevel build, java.util.function.Predicate<BlockState> counts) {
        return !Detached.children(build).isEmpty() || !Hosted.members(build).isEmpty() || blocks(build, counts);
    }

    public static boolean hasBlocks(ServerSubLevel build) {
        return blocks(build, state -> !HatDummyBlock.isDummy(state));
    }

    private static boolean blocks(ServerSubLevel build, java.util.function.Predicate<BlockState> counts) {
        for (var holder : build.getPlot().getLoadedChunks()) {
            var chunk = holder.getChunk();
            for (var section : chunk.getSections()) {
                if (section.hasOnlyAir()) continue;
                for (int y = 0; y < 16; y++)
                    for (int x = 0; x < 16; x++)
                        for (int z = 0; z < 16; z++) {
                            BlockState state = section.getBlockState(x, y, z);
                            if (!state.isAir() && counts.test(state))
                                return true;
                        }
            }
        }
        return false;
    }

    public static boolean hasStoredBuild(CompoundTag saved) {
        if (!saved.getList(CHILDREN, Tag.TAG_COMPOUND).isEmpty()) return true;
        CompoundTag chunks = saved.getCompound("plot").getCompound("chunks");
        for (String chunkKey : chunks.getAllKeys()) {
            CompoundTag sections = chunks.getCompound(chunkKey).getCompound("sections");
            for (String sectionKey : sections.getAllKeys()) {
                ListTag palette = sections.getCompound(sectionKey).getCompound("block_states")
                        .getList("palette", Tag.TAG_COMPOUND);
                for (int i = 0; i < palette.size(); i++) {
                    var id = net.minecraft.resources.ResourceLocation.tryParse(palette.getCompound(i).getString("Name"));
                    if (id == null) continue;
                    var block = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(id);
                    if (!block.defaultBlockState().isAir()
                            && !HatDummyBlock.isMount(block.defaultBlockState())) return true;
                }
            }
        }
        return false;
    }

    public static @Nullable ServerSubLevel releaseToPhysics(UUID token, ServerSubLevel build, double scale) {
        if (Hosted.isRoot(build)) {
            build = Hosted.unhost(build);
            if (build == null) return null;
        }
        ServerLevel level = build.getLevel();
        Map<ServerSubLevel, Pose3d> released = new LinkedHashMap<>();
        for (ServerSubLevel rider : Detached.children(build)) {
            Pose3d relative = Detached.relative(rider);
            ServerSubLevel free = relative == null ? null : Detached.release(rider);
            if (free == null) {
                reattach(released, build);
                return null;
            }
            released.put(free, relative);
        }
        CompoundTag data = payload(build);
        if (Detached.close(build) == null) {
            reattach(released, build);
            return null;
        }
        var serialized = dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelSerializer.fromData(data);
        ServerSubLevel physical = serialized == null ? null
                : dev.ryanhcode.sable.sublevel.storage.serialization.SubLevelSerializer.fullyLoad(level, serialized);
        if (physical == null) {
            ServerSubLevel restored = Detached.open(level, data.getUUID("uuid"), data.getCompound("plot"));
            if (restored != null) Detached.restoreName(data, restored);
            SuitYourselfApi.each(extension -> extension.restore(restored, data));
            Site site = SITES.get(token);
            if (restored != null && site != null) track(token, restored, site.host(), site.index());
            if (restored != null) reattach(released, restored);
            return null;
        }
        forget(token);
        HatStorage.getOrLoad(level).remove(token);
        if (!Pym.resize().request(physical).scaleTo(scale).immediate().submit().accepted()) {
            Sable.LOGGER.error("Could not set released build {} to scale {}", physical.getUniqueId(), scale);
        }
        physical.updateMergedMassData(1.0F);
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) container.physicsSystem().getPipeline().onStatsChanged(physical);
        PhysicsBodies.rebuildScaledCollider(physical);
        return physical;
    }

    private static void reattach(Map<ServerSubLevel, Pose3d> released, ServerSubLevel hat) {
        released.forEach((free, relative) -> {
            ServerSubLevel child = Detached.adopt(free);
            if (child == null) return;
            Detached.attach(child, hat, relative);
            Detached.rules(child, Rules.EDITABLE);
        });
    }

    public static @Nullable ServerSubLevel slice(UUID token, ServerSubLevel build, double scale) {
        ServerLevel level = build.getLevel();
        List<ServerSubLevel> riders = new ArrayList<>(Detached.children(build));
        double full = Math.max(Pym.scale().of(build), 1.0E-9D);
        for (ServerSubLevel rider : riders)
            rider.logicalPose().set(Detached.compose(build.logicalPose(), Detached.relative(rider)));
        ServerSubLevel piece = assembleAll(level, build);
        if (piece == null) return null;
        copyAnchor(build, piece);
        Map<ServerSubLevel, Double> pieces = new LinkedHashMap<>();
        pieces.put(piece, scale);
        boolean kept = false;
        for (ServerSubLevel rider : riders) {
            if (!blocks(level, rider).isEmpty()) {
                double goal = scale * Pym.scale().of(rider) / full;
                ServerSubLevel part = assembleAll(level, rider);
                if (part == null) {
                    kept = true;
                    continue;
                }
                pieces.put(part, goal);
            }
            Detached.discard(rider);
        }
        pieces.forEach((part, goal) -> sizeSliced(level, part, goal));
        if (kept) return piece;
        forget(token);
        Detached.discard(build);
        HatStorage.getOrLoad(level).remove(token);
        return piece;
    }

    private static List<BlockPos> blocks(ServerLevel level, ServerSubLevel source) {
        dev.ryanhcode.sable.companion.math.BoundingBox3ic bounds = source.getPlot().getBoundingBox();
        List<BlockPos> blocks = new ArrayList<>();
        if (bounds == null || bounds == dev.ryanhcode.sable.companion.math.BoundingBox3i.EMPTY) return blocks;
        for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            if (!level.getBlockState(pos).isAir()) blocks.add(pos.immutable());
        }
        return blocks;
    }

    private static @Nullable ServerSubLevel assembleAll(ServerLevel level, ServerSubLevel source) {
        List<BlockPos> blocks = blocks(level, source);
        if (blocks.isEmpty()) return null;
        dev.ryanhcode.sable.companion.math.BoundingBox3ic bounds = source.getPlot().getBoundingBox();
        ServerSubLevel piece;
        try {
            piece = dev.ryanhcode.sable.api.SubLevelAssemblyHelper.assembleBlocks(level, blocks.getFirst(), blocks,
                    new dev.ryanhcode.sable.companion.math.BoundingBox3i(bounds).expand(1, 1, 1));
        } catch (RuntimeException exception) {
            Sable.LOGGER.error("Could not slice build {} into a sublevel", source.getUniqueId(), exception);
            return null;
        }
        return piece;
    }

    private static void sizeSliced(ServerLevel level, ServerSubLevel piece, double scale) {
        if (!Pym.resize().request(piece).scaleTo(scale).immediate().submit().accepted()) {
            Sable.LOGGER.error("Could not set sliced build {} to scale {}", piece.getUniqueId(), scale);
        }
        piece.updateMergedMassData(1.0F);
        ServerSubLevelContainer container = SubLevelContainer.getContainer(level);
        if (container != null) container.physicsSystem().getPipeline().onStatsChanged(piece);
        PhysicsBodies.rebuildScaledCollider(piece);
    }

    public static void follow(UUID token, ServerSubLevel hat, ServerLevel level, BlockPos host, int[] offset) {
        follow(token, hat, level, host, 0, offset);
    }

    public static void follow(UUID token, ServerSubLevel hat, ServerLevel level, BlockPos host, int index, int[] offset) {
        Vector3d shift = new Vector3d(offset[0], offset[1], offset[2]);
        boolean hosted = Hosted.isRoot(hat);
        if (hosted) {
            Pose3d shown = new Pose3d();
            if (stand(shown, hat, level, host, index, shift)) Hosted.present(hat, shown);
        } else {
            stand(hat.logicalPose(), hat, level, host, index, shift);
        }
        for (ServerSubLevel part : CarriedBuilds.parts(hat)) HatSeats.follow(part);
        Vector3d head = head(hat, shift);
        Detached.anchor(hat, BlockPos.containing(head.x, head.y, head.z));
        watch(token, hat, level, host);
        if (hosted) publishHosted(token, hat, PUBLISHED.computeIfAbsent(token, ignored -> new HashSet<>()));
    }

    public static void watch(UUID token, ServerSubLevel hat, ServerLevel level, BlockPos near) {
        Collection<UUID> tracking = hat.getTrackingPlayers();
        Set<UUID> before = new HashSet<>(tracking);
        tracking.clear();
        BuildMirrorPayload payload = null;
        List<ServerPlayer> viewers = level.getChunkSource().chunkMap.getPlayers(new ChunkPos(near), false);
        boolean fresh = false;
        for (ServerPlayer viewer : viewers) {
            tracking.add(viewer.getUUID());
            if (before.contains(viewer.getUUID())) continue;
            fresh = true;
            if (payload == null) payload = mirror(token, hat);
            PacketDistributor.sendToPlayer(viewer, payload);
        }
        List<ServerSubLevel> parts = new ArrayList<>(Detached.children(hat));
        parts.addAll(Hosted.members(hat));
        for (ServerSubLevel part : parts) {
            fresh |= !part.getTrackingPlayers().containsAll(tracking);
            part.getTrackingPlayers().clear();
            part.getTrackingPlayers().addAll(tracking);
        }
        if (fresh) for (ServerPlayer viewer : viewers) level.getChunkSource().chunkMap.move(viewer);
    }

    public static boolean stand(Pose3d pose, SubLevel hat, Level level, BlockPos host, Vector3dc offset) {
        return stand(pose, hat, level, host, 0, offset);
    }

    public static boolean stand(Pose3d pose, SubLevel hat, Level level, BlockPos host, int index, Vector3dc offset) {
        BlockState state = level.getBlockState(host);
        if (!(state.getBlock() instanceof BuildHostBlock block)) return false;
        BuildHostBlockEntity entity = level.getBlockEntity(host) instanceof BuildHostBlockEntity found ? found : null;
        BuildHostBlockEntity.Site site = entity == null ? null : entity.site(index);
        Bone bone = site != null ? site.bone() : Bone.HEAD;
        Vec3 anchor = site != null ? site.centre() : block.anchor(state);
        Vector3d centre = new Vector3d(host.getX() + anchor.x, host.getY() + anchor.y, host.getZ() + anchor.z);
        Quaterniond orientation = new Quaterniond(site != null ? site.orientation() : block.orientation(state));
        ItemStack stack = site != null ? site.stack() : ItemStack.EMPTY;
        double scale = site != null ? site.scale() : gridScale(stack, bone);
        SubLevel parent = Sable.HELPER.getContaining(level, host);
        if (parent != null && parent != hat) {
            Pose3dc parentPose = parent.logicalPose();
            parentPose.transformPosition(centre);
            orientation = new Quaterniond(parentPose.orientation()).mul(orientation);
            scale *= parentPose.scale().x();
        }
        pose.rotationPoint().set(rotationPoint(hat, bone, offset, stack));
        pose.position().set(centre);
        pose.orientation().set(orientation);
        pose.scale().set(scale);
        return true;
    }

    public static void wear(Pose3d pose, SubLevel hat, LivingEntity wearer, Vector3dc offset, ItemStack headwear) {
        wear(pose, hat, wearer, offset, headwear, Bone.HEAD, null);
    }

    public static void wear(Pose3d pose, SubLevel hat, LivingEntity wearer, Vector3dc offset, ItemStack stack,
                            Bone bone, @Nullable HumanoidArm arm) {
        pose.set(HeldBuilds.frame(WearerRig.State.of(wearer, 1.0F), stack, bone, arm,
                rotationPoint(hat, bone, offset, stack)));
    }

    public static void hold(SubLevel hat, Vector3dc position, Quaterniond orientation, ItemStack headwear) {
        hold(hat, position, orientation, headwear, Bone.HEAD);
    }

    public static void hold(SubLevel hat, Vector3dc position, Quaterniond orientation, ItemStack stack, Bone bone) {
        Pose3d pose = hat.logicalPose();
        pose.rotationPoint().set(rotationPoint(hat, bone, new Vector3d(), stack));
        pose.position().set(position);
        pose.orientation().set(orientation);
        pose.scale().set(gridScale(stack, bone));
    }

    public static double gridScale(ItemStack stack, Bone bone) {
        if (bone == Bone.HEAD) return scale(stack);
        if (bone == Bone.HAND) return SUIT_SCALE;
        Handle handle = bone.part() == Bone.Part.HAND ? Handle.of(stack) : null;
        if (handle != null) return handle.scale() * handle.size(bone);
        return HardPointItem.SCALE;
    }

    public static Vector3d rotationPoint(SubLevel build, Bone bone, Vector3dc offset, ItemStack stack) {
        if (bone == Bone.HEAD) return head(build, offset, stack);
        return dummyCentre(build, bone).sub(offset);
    }

    public static BlockPos dummyOrigin(SubLevel build, Bone bone, int[] offset) {
        int[] size = bone.dummy();
        return build.getPlot().getCenterBlock().offset(-size[0] / 2 - offset[0], -size[1] / 2 - offset[1],
                -size[2] / 2 - offset[2]);
    }

    public static Vector3d dummyCentre(SubLevel build, Bone bone) {
        int[] size = bone.dummy();
        BlockPos centre = build.getPlot().getCenterBlock();
        return new Vector3d(centre.getX() - size[0] / 2 + size[0] / 2.0, centre.getY() - size[1] / 2 + size[1] / 2.0,
                centre.getZ() - size[2] / 2 + size[2] / 2.0);
    }

    public static HeadwearFit fit(ItemStack headwear) {
        if (headwear.is(ModItems.SKULL_CAP.get())) return SKULL_CAP;
        HeadwearFit extra = SuitYourselfApi.fitOf(headwear);
        if (extra != null) return extra;
        if (headwear.is(Items.DRAGON_HEAD)) return DRAGON;
        if (isSkull(headwear)) return SKULL;
        return HELMET;
    }

    public static double scale(ItemStack headwear) {
        return fit(headwear).widthPixels() / GRID_WIDTH;
    }

    private static boolean isSkull(ItemStack headwear) {
        return headwear.getItem() instanceof BlockItem item && item.getBlock() instanceof AbstractSkullBlock;
    }

    public static Vector3d head(SubLevel hat, Vector3dc offset, ItemStack headwear) {
        HeadwearFit fit = fit(headwear);
        double scale = fit.widthPixels() / GRID_WIDTH;
        return head(hat, offset).sub(0.0, fit.liftPixels() / 16.0 / scale, fit.depthPixels() / 16.0 / scale);
    }

    public static void rememberAnchor(ServerSubLevel build, BlockPos scaffoldOrigin) {
        var bounds = build.getPlot().getBoundingBox();
        if (bounds == null || bounds == dev.ryanhcode.sable.companion.math.BoundingBox3i.EMPTY) return;
        CompoundTag data = build.getUserDataTag() == null ? new CompoundTag() : build.getUserDataTag().copy();
        data.putIntArray(ANCHOR, new int[] {bounds.minX() - scaffoldOrigin.getX(),
                bounds.minY() - scaffoldOrigin.getY(), bounds.minZ() - scaffoldOrigin.getZ()});
        build.setUserDataTag(data);
    }

    public static void copyAnchor(ServerSubLevel from, ServerSubLevel to) {
        CompoundTag source = from.getUserDataTag();
        if (source == null || !source.contains(ANCHOR, Tag.TAG_INT_ARRAY)) return;
        CompoundTag data = to.getUserDataTag() == null ? new CompoundTag() : to.getUserDataTag().copy();
        data.putIntArray(ANCHOR, source.getIntArray(ANCHOR));
        to.setUserDataTag(data);
    }

    public static int @Nullable [] anchor(@Nullable CompoundTag userData) {
        if (userData == null || !userData.contains(ANCHOR, Tag.TAG_INT_ARRAY)) return null;
        int[] anchor = userData.getIntArray(ANCHOR);
        return anchor.length == 3 ? anchor : null;
    }

    public static BlockPos scaffoldOrigin(SubLevel child, int size, int[] offset) {
        return child.getPlot().getCenterBlock().offset(-size / 2 - offset[0], -size / 2 - offset[1], -size / 2 - offset[2]);
    }

    public static Vector3d head(SubLevel hat, Vector3dc offset) {
        BlockPos centre = hat.getPlot().getCenterBlock();
        return new Vector3d(centre.getX(), centre.getY(), centre.getZ()).sub(offset);
    }

    public static int[] offset(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        int[] offset = data == null ? new int[0] : data.copyTag().getIntArray(OFFSET);
        return offset.length == 3 ? offset : new int[3];
    }

    public static Vector3d offsetVector(ItemStack stack) {
        int[] offset = offset(stack);
        return new Vector3d(offset[0], offset[1], offset[2]);
    }

    public static void writeOffset(CompoundTag data, int[] offset) {
        if (offset[0] == 0 && offset[1] == 0 && offset[2] == 0) data.remove(OFFSET);
        else data.putIntArray(OFFSET, offset.clone());
    }

    public static int[] readOffset(CompoundTag data) {
        int[] offset = data.getIntArray(OFFSET);
        data.remove(OFFSET);
        return offset.length == 3 ? offset : new int[3];
    }

    public static void onLevelSave(LevelEvent.Save event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (Map.Entry<UUID, Site> entry : List.copyOf(SITES.entrySet())) {
            if (entry.getValue().hat().getLevel() == level) save(entry.getKey());
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        for (UUID token : List.copyOf(SITES.keySet())) close(token);
    }

    private BuildSites() {}
}
