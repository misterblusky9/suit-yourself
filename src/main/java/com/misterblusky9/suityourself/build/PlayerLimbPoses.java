package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.network.LimbPosePayload;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

public final class PlayerLimbPoses {
    public static final int RIGHT_ARM = 1, LEFT_ARM = 2, RIGHT_LEG = 3, LEFT_LEG = 4, TORSO = 5;
    public static final int COUNT = 6;
    public enum TorsoFrame {
        GRAVITY, LOOK_VECTOR, DISABLED, NATURAL, UPRIGHT, HORIZONTAL, DAMPENED;
        public boolean requiresRecording() { return this == GRAVITY; }
        public boolean usesNatural() { return this == NATURAL; }
        public boolean allowsGroundRelease() { return this == NATURAL || this == UPRIGHT || this == DISABLED || this == DAMPENED; }
        public TorsoFrame next() { return values()[(ordinal() + 1) % values().length]; }
        public static TorsoFrame load(String name) {
            try { return valueOf(name); }
            catch (IllegalArgumentException ignored) { return GRAVITY; }
        }
    }
    public record Drive(float swing, float raise, float authority, TorsoFrame frame) {
        public Drive(float swing, float raise, float authority) {
            this(swing, raise, authority, TorsoFrame.GRAVITY);
        }
        public Vector3d blend(double x, double y, double z, boolean right) {
            Vector3d target = WearerRig.limbRotation(swing, raise, right);
            return new Quaterniond().rotationZYX(z, y, x)
                    .slerp(new Quaterniond().rotationZYX(target.z, target.y, target.x), authority)
                    .getEulerAnglesZYX(new Vector3d());
        }
    }
    public record Snapshot(Drive[] parts, @Nullable PlayerPostures.Hold posture) {
        public Snapshot { parts = parts.clone(); }
        @Override public Drive[] parts() { return parts.clone(); }
        public @Nullable Drive part(int part) { return parts[part]; }
        public float authority(int part) { return parts[part] == null ? 0 : parts[part].authority(); }
        public boolean legs() { return authority(RIGHT_LEG) > 0 || authority(LEFT_LEG) > 0; }
        public double speed() { return 1.0 - 0.5 * (authority(RIGHT_LEG) + authority(LEFT_LEG)); }
        @Override public boolean equals(Object other) {
            return other instanceof Snapshot snapshot && Arrays.equals(parts, snapshot.parts)
                    && java.util.Objects.equals(posture, snapshot.posture);
        }
        @Override public int hashCode() { return 31 * Arrays.hashCode(parts) + java.util.Objects.hashCode(posture); }
    }
    public static final Snapshot EMPTY = new Snapshot(new Drive[COUNT], null);
    private static final Map<Player, Snapshot> SERVER = new WeakHashMap<>(), CLIENT = new WeakHashMap<>();
    private static final Map<ServerPlayer, Map<BlockPos, Drive[]>> PENDING = new WeakHashMap<>();

    public static @Nullable Drive blendClaims(java.util.List<Drive> claims) {
        double weight = 0, swing = 0, raise = 0;
        for (Drive d : claims) {
            weight += d.authority();
            swing += d.swing() * d.authority();
            raise += d.raise() * d.authority();
        }
        return weight <= 0 ? null : new Drive((float) (swing / weight), (float) (raise / weight), (float) Math.min(1, weight));
    }

    public static Snapshot get(LivingEntity entity) {
        if (!(entity instanceof Player player)) return EMPTY;
        return (player.level().isClientSide ? CLIENT : SERVER).getOrDefault(player, EMPTY);
    }

    public static void receive(Player player, Snapshot snapshot) {
        if (snapshot.equals(EMPTY)) CLIENT.remove(player); else CLIENT.put(player, snapshot);
    }

    public static void submit(ServerPlayer player, BlockPos source, int mask, float[] angles, float authority) {
        submit(player, source, mask, angles, authority, TorsoFrame.GRAVITY);
    }

    public static void submit(ServerPlayer player, BlockPos source, int mask, float[] angles, float authority,
                              TorsoFrame frame) {
        if (authority <= 0 || !Float.isFinite(authority) || player.isRemoved()) return;
        Drive[] claims = new Drive[COUNT];
        for (int i = 1; i < COUNT; i++) {
            if ((mask & (1 << i)) == 0 || !Float.isFinite(angles[2*i]) || !Float.isFinite(angles[2*i+1])) continue;
            claims[i] = new Drive(angles[2*i], angles[2*i+1], Math.min(1, authority),
                    i == TORSO ? frame : TorsoFrame.GRAVITY);
        }
        PENDING.computeIfAbsent(player, ignored -> new java.util.HashMap<>()).put(source.immutable(), claims);
    }

    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            var claims = PENDING.get(player);
            Drive[] parts = new Drive[COUNT];
            if (claims != null && player.isAlive()) {
                var valid = claims.entrySet().stream()
                        .filter(e -> CarriedBuilds.wearer(player.serverLevel(), e.getKey()) == player)
                        .sorted(Map.Entry.comparingByKey()).map(Map.Entry::getValue).toList();
                for (int i = 1; i < COUNT; i++) {
                    var limbClaims = new java.util.ArrayList<Drive>();
                    for (Drive[] source : valid) {
                        Drive claim = source[i];
                        if (claim == null) continue;
                        if (i == TORSO) {
                            if (parts[i] == null || claim.authority() > parts[i].authority()) parts[i] = claim;
                        } else limbClaims.add(claim);
                    }
                    if (i != TORSO) parts[i] = blendClaims(limbClaims);
                }
            }
            Snapshot old = get(player);
            Snapshot next = new Snapshot(parts, PlayerPostures.next(player, false, old.posture()));
            if (next.equals(EMPTY)) SERVER.remove(player); else SERVER.put(player, next);
            if (!old.equals(next))
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new LimbPosePayload(player.getId(), next));
            if (next.legs()) {
                if (player.isSprinting()) player.setSprinting(false);
                if (player.isShiftKeyDown()) player.setShiftKeyDown(false);
            }
            if (!next.equals(EMPTY) && player.tickCount % 20 == 0 && old.equals(next))
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, new LimbPosePayload(player.getId(), next));
        }
        PENDING.clear();
    }

    public static void onTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer target) {
            Snapshot snapshot = get(target);
            if (!snapshot.equals(EMPTY)) PacketDistributor.sendToPlayer(viewer, new LimbPosePayload(target.getId(), snapshot));
        }
    }

    public static void onStopping(ServerStoppingEvent event) { SERVER.clear(); PENDING.clear(); PlayerPostures.clear(); }
    private PlayerLimbPoses() {}
}
