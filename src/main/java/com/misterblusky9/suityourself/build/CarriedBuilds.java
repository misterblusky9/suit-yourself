package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.advancement.HatAdvancements;
import com.misterblusky9.suityourself.block.HatStandBlockEntity.NameEgg;
import com.misterblusky9.suityourself.compat.WornHats;
import com.misterblusky9.suityourself.SuitYourselfConfig;
import com.misterblusky9.suityourself.api.SuitYourselfApi;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.network.BuildMirrorPayload;
import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.Pym;
import net.minecraft.network.chat.Component;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.handle.RigidBodyHandle;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerListener;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.function.Consumer;

public final class CarriedBuilds {
    private static final double POP_SPEED = 6.0D;
    private static final double POP_TUMBLE = 4.0D;

    private static final class Live {
        ServerSubLevel hat;
        final Set<UUID> riders = new HashSet<>();
        int kept;
        boolean whole;
        ItemStack stack = ItemStack.EMPTY;
        @Nullable ServerPlayer wearer;

        Live(ServerSubLevel hat) {
            this.hat = hat;
        }
    }

    private static final Map<UUID, Live> LIVE = new HashMap<>();
    private static final Map<AbstractContainerMenu, Boolean> LISTENED = new WeakHashMap<>();
    private static int now;

    public static void keep(ServerLevel level, UUID token, BlockPos near, ItemStack stack, Consumer<ServerSubLevel> pose) {
        keep(level, token, Bone.HEAD, near, stack, pose, () -> {}, null);
    }

    public static void keep(ServerLevel level, UUID token, BlockPos near, ItemStack stack, Consumer<ServerSubLevel> pose,
                            Runnable stamped) {
        keep(level, token, Bone.HEAD, near, stack, pose, stamped, null);
    }

    public static void keep(ServerLevel level, UUID token, Bone bone, BlockPos near, ItemStack stack,
                            Consumer<ServerSubLevel> pose, Runnable stamped) {
        keep(level, token, bone, near, stack, pose, stamped, null);
    }

    private static void keep(ServerPlayer player, UUID token, Bone bone, ItemStack stack, Consumer<ServerSubLevel> pose,
                             @Nullable ServerPlayer wearer) {
        keep(player.serverLevel(), token, bone, player.blockPosition(), stack, pose,
                () -> player.containerMenu.broadcastChanges(), wearer);
    }

    private static void keep(ServerLevel level, UUID token, Bone bone, BlockPos near, ItemStack stack,
                             Consumer<ServerSubLevel> pose, Runnable stamped, @Nullable ServerPlayer wearer) {
        if (BuildSites.live(token) != null || !BuildSites.settle(level, token, stack, bone)) {
            BuildHostBlockEntity.strip(stack, bone);
            return;
        }
        Live live = LIVE.get(token);
        if (live != null && live.hat.isRemoved()) {
            LIVE.remove(token);
            live = null;
        }
        if (live != null && live.hat.getLevel() != level) {
            close(token);
            live = null;
        }
        if (live != null && live.kept == now && live.stack != stack) {
            BuildHostBlockEntity.strip(stack, bone);
            return;
        }
        if (live == null) {
            ServerSubLevel opened = BuildSites.load(level, token);
            if (opened == null) return;
            Pieces.stampEpoch(stack, bone, BuildSites.claim(level, token));
            stamped.run();
            live = new Live(opened);
            LIVE.put(token, live);
        }
        live.kept = now;
        live.stack = stack;
        if (live.wearer != null && wearer == null) unseat(live.hat);
        live.wearer = wearer;
        if (Hosted.isRoot(live.hat)) {
            Pose3d current = new Pose3d(live.hat.logicalPose());
            pose.accept(live.hat);
            Pose3d shown = new Pose3d(live.hat.logicalPose());
            live.hat.logicalPose().set(current);
            Hosted.present(live.hat, shown);
        } else {
            pose.accept(live.hat);
            if (BuildSites.hasBuild(live.hat) || openRiders(live.hat) && BuildSites.hasBuild(live.hat))
                BuildSites.tryHost(token, live.hat);
        }
        if (wearer != null) {
            for (ServerSubLevel part : parts(live.hat)) {
                HatSeats.unseat(part, rider -> tooBig(rider, wearer));
                HatSeats.follow(part);
            }
        }
        BuildSites.watch(token, live.hat, level, near);
        if (Hosted.isRoot(live.hat)) BuildSites.publishHosted(token, live.hat, live.riders);
    }

    public static boolean holds(UUID token) {
        Live live = LIVE.get(token);
        return live != null && !live.hat.isRemoved();
    }

    public static boolean isHat(ServerSubLevel subLevel) {
        return live(subLevel) != null;
    }

    public static boolean belongsToHat(@Nullable dev.ryanhcode.sable.sublevel.SubLevel subLevel) {
        if (!(subLevel instanceof ServerSubLevel at)) return false;
        Set<ServerSubLevel> seen = new HashSet<>();
        while (at != null && seen.add(at)) {
            if (isHat(at) || BuildSites.isAttached(at)) return true;
            ServerSubLevel root = Hosted.rootOf(at);
            if (root != null && root != at && (isHat(root) || BuildSites.isAttached(root))) return true;
            at = Detached.parent(at);
        }
        return false;
    }

    public static boolean isWorn(ServerSubLevel hat) {
        Live live = live(hat);
        return live != null && live.wearer != null;
    }

    public static boolean wornBy(dev.ryanhcode.sable.sublevel.SubLevel subLevel, Entity entity) {
        if (!(subLevel instanceof ServerSubLevel server)) return false;
        ServerSubLevel root = Hosted.rootOf(server);
        Live live = live(root == null ? server : root);
        return live != null && live.wearer != null && entity.getRootVehicle() == live.wearer.getRootVehicle();
    }

    public static void flush(UUID token) {
        Live live = LIVE.get(token);
        if (live != null && !live.hat.isRemoved()) save(token, live.hat, live.stack, live.whole);
    }

    public static boolean openRiders(ServerSubLevel hat) {
        for (Map.Entry<UUID, Live> entry : LIVE.entrySet()) {
            Live live = entry.getValue();
            if (live.hat != hat) continue;
            if (!live.whole) live.whole = !Detached.children(hat).isEmpty()
                    || BuildSites.openRiders(hat.getLevel(), entry.getKey(), hat);
            return live.whole;
        }
        return true;
    }

    public static void replaced(ServerSubLevel before, ServerSubLevel after) {
        SuitYourselfApi.each(extension -> extension.carry(before, after));
        BuildSites.replaced(before, after);
        for (Live live : LIVE.values()) {
            if (live.hat == before) live.hat = after;
        }
    }

    private record Worn(ItemStack stack, PieceKind kind, @Nullable HumanoidArm arm) {}

    private static List<Worn> wornPieces(LivingEntity wearer) {
        List<Worn> worn = new ArrayList<>();
        ItemStack head = wearer.getItemBySlot(EquipmentSlot.HEAD);
        if (BuildHostBlockEntity.token(head) == null) {
            ItemStack cosmetic = WornHats.find(wearer);
            if (cosmetic != null) head = cosmetic;
        }
        if (Pieces.any(head)) worn.add(new Worn(head, PieceKind.HEAD, null));
        ItemStack helmet = wearer.getItemBySlot(EquipmentSlot.HEAD);
        if (helmet != head && Pieces.any(helmet)) worn.add(new Worn(helmet, PieceKind.HEAD, null));
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET,
                EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND}) {
            ItemStack stack = wearer.getItemBySlot(slot);
            PieceKind kind = PieceKind.wornFrom(slot, stack);
            if (kind == null || !Pieces.any(stack)) continue;
            HumanoidArm arm = slot == EquipmentSlot.MAINHAND ? wearer.getMainArm()
                    : slot == EquipmentSlot.OFFHAND ? wearer.getMainArm().getOpposite() : null;
            worn.add(new Worn(stack, kind, arm));
        }
        return worn;
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Aiming.tick(player);
        WearerRig.track(player);
        UUID wornHat = null;
        ItemStack hatStack = ItemStack.EMPTY;
        List<ServerSubLevel> hardPoints = new ArrayList<>();
        for (Worn piece : wornPieces(player)) {
            ItemStack stack = piece.stack();
            adoptCreator(player, stack);
            for (Bone bone : piece.kind().bones()) {
                UUID token = Pieces.token(stack, bone);
                if (token == null) continue;
                Vector3d offset = vector(Pieces.offset(stack, bone));
                keep(player, token, bone, stack,
                        hat -> BuildSites.wear(hat.logicalPose(), hat, player, offset, stack, bone, piece.arm()), player);
                Live live = LIVE.get(token);
                if (live != null && live.stack == stack && token.equals(Pieces.token(stack, bone))) {
                    Pieces.stampName(stack, bone, live.hat.getName());
                    Sight.refresh(stack, bone, live.hat);
                }
                if (bone.bodySpot() && live != null && live.stack == stack) hardPoints.add(live.hat);
            }
            if (piece.kind() == PieceKind.HEAD && BuildHostBlockEntity.token(stack) != null) {
                wornHat = BuildHostBlockEntity.token(stack);
                hatStack = stack;
            }
        }
        HardPointPush.apply(player, hardPoints);
        Live wornLive = wornHat == null ? null : LIVE.get(wornHat);
        HatAdvancements.worn(player, wornHat,
                wornLive != null && wornLive.hat.getLevel() == player.serverLevel() ? wornLive.hat : null,
                hatStack.isEmpty() ? player.getItemBySlot(EquipmentSlot.HEAD) : hatStack);
        if (LISTENED.putIfAbsent(player.inventoryMenu, Boolean.TRUE) == null) listen(player);
    }

    private static Vector3d vector(int[] offset) {
        return new Vector3d(offset[0], offset[1], offset[2]);
    }

    private static void listen(ServerPlayer player) {
        for (ItemStack stack : player.getInventory().items) arrived(player, stack);
        player.inventoryMenu.addSlotListener(new ContainerListener() {
            @Override
            public void slotChanged(AbstractContainerMenu menu, int slot, ItemStack stack) {
                arrived(player, stack);
            }

            @Override
            public void dataChanged(AbstractContainerMenu menu, int index, int value) {}
        });
    }

    private static void arrived(ServerPlayer player, ItemStack stack) {
        List<Bone> bones = Pieces.built(stack);
        if (bones.isEmpty()) return;
        for (Bone bone : bones) BuildSites.settle(player.serverLevel(), Pieces.token(stack, bone), stack, bone);
        adoptCreator(player, stack);
    }

    private static void adoptCreator(ServerPlayer player, ItemStack stack) {
        for (Bone bone : Pieces.built(stack)) {
            if (Pieces.creator(stack, bone) == null) Pieces.stampCreator(stack, bone, player.getGameProfile().getName());
        }
    }

    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        LivingEntity entity = event.getEntity();
        if (entity instanceof Player || !(entity.level() instanceof ServerLevel level)) return;
        ItemStack stack = event.getTo();
        for (Bone bone : Pieces.built(stack)) {
            UUID token = Pieces.token(stack, bone);
            Live live = LIVE.get(token);
            boolean carried = live != null && live.kept >= now - 1 && live.stack != stack
                    && token.equals(Pieces.token(live.stack, bone));
            if (carried || BuildSites.live(token) != null || !BuildSites.current(level, token, stack, bone))
                BuildHostBlockEntity.strip(stack, bone);
        }
    }

    public static void onJump(LivingEvent.LivingJumpEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        ItemStack head = player.getItemBySlot(EquipmentSlot.HEAD);
        if (BuildHostBlockEntity.token(head) == null) {
            ItemStack cosmetic = WornHats.find(player);
            if (cosmetic != null) head = cosmetic;
        }
        if (NameEgg.of(head) != NameEgg.RHYGUY) return;
        UUID token = BuildHostBlockEntity.token(head);
        Live live = LIVE.get(token);
        if (live == null || live.hat.isRemoved() || live.hat.getLevel() != player.serverLevel()
                || !BuildSites.hasBuild(live.hat)) return;
        if (!Hosted.isRoot(live.hat) && !openRiders(live.hat)) return;
        LIVE.remove(token);
        SuitYourselfApi.each(extension -> extension.forget(token));
        unseat(live.hat);
        ServerSubLevel hat = Hosted.isRoot(live.hat) ? Hosted.unhost(live.hat) : live.hat;
        if (hat == null) return;
        BuildSites.disassemble(hat);
        for (ServerSubLevel child : Detached.children(hat)) BuildSites.disassemble(child);
        BuildSites.rememberAnchor(hat, BuildSites.scaffoldOrigin(hat,
                ModBlocks.HAT_STAND.get().scaffoldSize(), BuildSites.offset(head)));
        UUID id = hat.getUniqueId();
        ServerSubLevel popped = BuildSites.slice(token, hat, BuildSites.RELEASE_SCALE);
        ServerSubLevel back = Detached.find(id);
        if (back != null) {
            live.hat = back;
            LIVE.put(token, live);
            if (popped != null) save(token, back, head, live.whole);
        }
        if (popped == null) return;
        if (back == null) {
            BuildHostBlockEntity.strip(head, Bone.HEAD);
            player.containerMenu.broadcastChanges();
        }
        RigidBodyHandle handle = RigidBodyHandle.of(popped);
        if (handle == null) return;
        double yaw = Math.toRadians(player.getYHeadRot());
        handle.addLinearAndAngularVelocity(new Vector3d(0.0D, POP_SPEED, 0.0D),
                new Vector3d(Math.cos(yaw), 0.0D, Math.sin(yaw)).mul(-POP_TUMBLE));
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (Map.Entry<UUID, Live> entry : List.copyOf(LIVE.entrySet())) {
            if (entry.getValue().kept != now) close(entry.getKey());
        }
        now++;
    }

    public static List<ServerSubLevel> worn(ServerPlayer player) {
        List<ServerSubLevel> worn = new ArrayList<>();
        for (Worn piece : wornPieces(player)) {
            for (Bone bone : piece.kind().bones()) {
                UUID token = Pieces.token(piece.stack(), bone);
                Live live = token == null ? null : LIVE.get(token);
                if (live != null && !live.hat.isRemoved() && live.hat.getLevel() == player.serverLevel())
                    worn.add(live.hat);
            }
        }
        return worn;
    }

    public static @Nullable ServerSubLevel wornHat(ServerPlayer player) {
        for (Worn piece : wornPieces(player)) {
            if (piece.kind() != PieceKind.HEAD) continue;
            UUID token = BuildHostBlockEntity.token(piece.stack());
            Live live = token == null ? null : LIVE.get(token);
            return live != null && live.hat.getLevel() == player.serverLevel() ? live.hat : null;
        }
        return null;
    }

    public static boolean wears(LivingEntity wearer, java.util.function.Predicate<BlockState> test) {
        for (Live live : LIVE.values()) {
            if (live.wearer != wearer || live.hat.isRemoved()) continue;
            for (ServerSubLevel part : parts(live.hat)) {
                var bounds = part.getPlot().getBoundingBox();
                if (bounds == null || bounds == dev.ryanhcode.sable.companion.math.BoundingBox3i.EMPTY) continue;
                for (BlockPos pos : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                        bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
                    BlockState state = part.getLevel().getBlockState(pos);
                    if (!state.isAir() && !HatDummyBlock.isDummy(state) && test.test(state)) return true;
                }
            }
        }
        return false;
    }

    public static void close(UUID token) {
        SuitYourselfApi.each(extension -> extension.forget(token));
        Live live = LIVE.remove(token);
        if (live == null) return;
        unseat(live.hat);
        ServerSubLevel hat = Hosted.isRoot(live.hat) ? Hosted.unhost(live.hat) : live.hat;
        if (hat == null) return;
        BuildSites.disassemble(hat);
        save(token, hat, live.stack, live.whole);
        SuitYourselfApi.each(extension -> extension.closing(hat));
        for (ServerSubLevel child : Detached.children(hat)) Detached.close(child);
        Detached.close(hat);
    }

    private static void save(UUID token, ServerSubLevel hat, ItemStack stack, boolean whole) {
        HatStorage storage = HatStorage.getOrLoad(hat.getLevel());
        if (!storage.contains(token)) return;
        storage.edit(token, saved -> {
            if (!whole) BuildSites.stamp(hat.getLevel(), saved);
            saved.put("plot", hat.getPlot().save());
            Detached.storeName(saved, hat);
            if (whole) {
                saved.remove(BuildSites.LINKED);
                BuildSites.storeRiders(saved, hat);
            }
            SuitYourselfApi.each(extension -> extension.store(saved, hat));
        });
        if (Pieces.carries(stack, token)) storage.remember(token, stack, hat.getLevel().registryAccess());
    }

    static void unseat(ServerSubLevel hat) {
        for (ServerSubLevel part : parts(hat)) HatSeats.unseat(part);
    }

    public static void onMount(EntityMountEvent event) {
        if (!event.isMounting() || event.getLevel().isClientSide()) return;
        if (!seatable(event.getEntityBeingMounted(), event.getEntityMounting())) event.setCanceled(true);
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (!wornAt(event.getLevel(), event.getPos())) return;
        if (wearerAt(event.getLevel(), event.getPos(), event.getEntity())) return;
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (SuitYourselfApi.any(extension -> extension.isSeat(state))
                && !event.getEntity().isSecondaryUseActive() && DyeColor.getColor(event.getItemStack()) == null) {
            event.setUseItem(TriState.FALSE);
            return;
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.FAIL);
    }

    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (wornAt(event.getLevel(), event.getPos())) event.setCanceled(true);
    }

    public static final TagKey<Block> WEARER_UNUSABLE =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(com.misterblusky9.suityourself.SuitYourself.MOD_ID, "wearer_unusable"));

    public static boolean wearerUsable(BlockState state) {
        return !state.is(WEARER_UNUSABLE) && !SuitYourselfApi.any(extension -> extension.isSeat(state));
    }

    public static void onWearerUse(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        if (player.isSpectator() || !wornAt(level, event.getPos()) || !wearerAt(level, event.getPos(), player)) return;
        event.setCanceled(true);
        BlockState state = level.getBlockState(event.getPos());
        if (!wearerUsable(state)) {
            event.setCancellationResult(InteractionResult.PASS);
            return;
        }
        InteractionHand hand = event.getHand();
        boolean onTin = onTin(level, event.getPos());
        InteractionResult used = HeldBuilds.use(player, hand, as -> {
            ItemInteractionResult result = state.useItemOn(player.getItemInHand(as), level, player, as, event.getHitVec());
            if (result != ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION || hand != InteractionHand.MAIN_HAND)
                return result.result();
            return state.useWithoutItem(level, player, event.getHitVec());
        });
        event.setCancellationResult(onTin ? still(used) : used);
    }

    public static void onWearerInteract(PlayerInteractEvent.EntityInteractSpecific event) {
        Level level = event.getLevel();
        Player player = event.getEntity();
        BlockPos pos = event.getTarget().blockPosition();
        if (!wornAt(level, pos) || !wearerAt(level, pos, player) || !onTin(level, pos)) return;
        event.setCanceled(true);
        event.setCancellationResult(still(event.getTarget().interactAt(player, event.getLocalPos(), event.getHand())));
    }

    private static InteractionResult still(InteractionResult result) {
        return result.shouldSwing() ? InteractionResult.CONSUME : result;
    }

    private static boolean onTin(Level level, BlockPos pos) {
        if (level.isClientSide())
            return com.misterblusky9.suityourself.client.BuildMirrors.onTin(Sable.HELPER.getContaining(level, pos));
        return Handle.of(carrier(level, pos)) == Handle.PIE_TIN;
    }

    private static boolean wearerAt(Level level, BlockPos pos, Player player) {
        if (level.isClientSide())
            return com.misterblusky9.suityourself.client.BuildMirrors.wearerOf(Sable.HELPER.getContaining(level, pos)) == player;
        ServerSubLevel root = rootHat(Sable.HELPER.getContaining(level, pos));
        Live live = root == null ? null : live(root);
        return live != null && live.wearer == player;
    }

    public static @Nullable ServerPlayer wearer(Level level, BlockPos pos) {
        if (level.isClientSide()) return null;
        ServerSubLevel root = rootHat(Sable.HELPER.getContaining(level, pos));
        Live live = root == null ? null : live(root);
        return live == null || live.hat.isRemoved() ? null : live.wearer;
    }

    static @Nullable ServerPlayer holder(ServerSubLevel root) {
        Live live = live(root);
        if (live == null || live.hat.isRemoved() || live.wearer == null) return null;
        for (InteractionHand hand : InteractionHand.values())
            if (live.wearer.getItemInHand(hand) == live.stack) return live.wearer;
        return null;
    }

    public static ItemStack carrier(Level level, BlockPos pos) {
        if (level.isClientSide()) return ItemStack.EMPTY;
        ServerSubLevel root = rootHat(Sable.HELPER.getContaining(level, pos));
        Live live = root == null ? null : live(root);
        return live == null ? ItemStack.EMPTY : live.stack;
    }

    private static boolean wornAt(Level level, BlockPos pos) {
        if (level.isClientSide()) return com.misterblusky9.suityourself.client.BuildMirrors.wornAt(pos);
        ServerSubLevel root = rootHat(Sable.HELPER.getContaining(level, pos));
        return root != null && isWorn(root);
    }

    private static boolean seatable(Entity vehicle, Entity rider) {
        ServerSubLevel root = rootHat(Sable.HELPER.getContaining(vehicle));
        if (root == null || BuildSites.isAttached(root)) return true;
        Live live = live(root);
        return live != null && live.wearer != null && !carries(rider, live.wearer) && !tooBig(rider, live.wearer);
    }

    private static boolean tooBig(Entity rider, Entity wearer) {
        double ratio = SuitYourselfConfig.hatSeatMinWearerRatio();
        if (ratio <= 0.0D || Pym.entities().scaleOf(wearer) >= ratio * Pym.entities().scaleOf(rider)) return false;
        if (rider instanceof Player player) player.displayClientMessage(Component.translatable("suityourself.message.seat_too_small"), true);
        return true;
    }

    private static boolean carries(Entity rider, Entity wearer) {
        Set<Entity> seen = new HashSet<>();
        Entity at = wearer;
        while (at != null && seen.add(at)) {
            if (at == rider) return true;
            Entity vehicle = at.getVehicle();
            if (vehicle == null) return false;
            ServerSubLevel root = rootHat(Sable.HELPER.getContaining(vehicle));
            Live live = root == null ? null : live(root);
            at = live != null && live.wearer != null ? live.wearer : vehicle;
        }
        return false;
    }

    static @Nullable ServerSubLevel rootHat(@Nullable dev.ryanhcode.sable.sublevel.SubLevel subLevel) {
        if (!(subLevel instanceof ServerSubLevel at)) return null;
        Set<ServerSubLevel> seen = new HashSet<>();
        while (at != null && seen.add(at)) {
            if (BuildSites.isAttached(at) || live(at) != null) return at;
            ServerSubLevel root = Hosted.rootOf(at);
            at = root != null && root != at ? root : Detached.parent(at);
        }
        return null;
    }

    private static @Nullable Live live(ServerSubLevel hat) {
        for (Live live : LIVE.values()) if (live.hat == hat) return live;
        return null;
    }

    static List<ServerSubLevel> parts(ServerSubLevel hat) {
        List<ServerSubLevel> parts = new java.util.ArrayList<>();
        parts.add(hat);
        parts.addAll(Detached.children(hat));
        parts.addAll(Hosted.members(hat));
        return parts;
    }

    public static @Nullable BuildMirrorPayload mirror(UUID token, ServerPlayer viewer) {
        Live live = LIVE.get(token);
        if (live == null || live.hat.getLevel() != viewer.serverLevel()) return null;
        live.hat.getTrackingPlayers().add(viewer.getUUID());
        if (Hosted.isRoot(live.hat)) return BuildSites.mirror(token, live.hat);
        CompoundTag children = BuildSites.mirrorChildren(live.hat.getLevel(), token);
        SuitYourselfApi.each(extension -> extension.snapshot(children, live.hat));
        SuitYourselfApi.each(extension -> extension.stamp(children, live.hat.getUserDataTag()));
        return new BuildMirrorPayload(token, Detached.mirrorPlot(live.hat), children);
    }

    public static void onLevelSave(LevelEvent.Save event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (Map.Entry<UUID, Live> entry : LIVE.entrySet()) {
            if (entry.getValue().hat.getLevel() == level) save(entry.getKey(), entry.getValue().hat, entry.getValue().stack,
                    entry.getValue().whole);
        }
    }

    public static void onServerStopping(ServerStoppingEvent event) {
        for (UUID token : List.copyOf(LIVE.keySet())) close(token);
    }

    private CarriedBuilds() {}
}
