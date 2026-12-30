package com.misterblusky9.suityourself.build;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

public final class PlayerPostures {
    public record Hold(Pose pose, float pitch) {}
    private record Override(@Nullable Hold hold) {}
    private static final Map<ServerPlayer, Override> MANUAL = new WeakHashMap<>();
    private static final Map<Player, Pose> REQUESTED = new WeakHashMap<>();

    public static boolean locomotor(Pose pose) {
        return pose == Pose.STANDING || pose == Pose.CROUCHING || pose == Pose.SWIMMING;
    }

    public static boolean eligible(Player player) {
        return player.isAlive() && !player.isSpectator() && !player.isPassenger() && !player.isSleeping()
                && !player.isAutoSpinAttack() && (!player.isFallFlying() || SuitDynamics.active(player));
    }

    public static @Nullable Hold capture(Player player) {
        Pose pose = player.getPose();
        if (!eligible(player)) return null;
        if (pose == Pose.FALL_FLYING && SuitDynamics.active(player))
            return new Hold(Pose.SWIMMING, -90.0F - player.getXRot());
        if (!locomotor(pose)) return null;
        return new Hold(pose, pose == Pose.SWIMMING
                ? (player.isInWater() ? -90.0F - player.getXRot() : -90.0F) : 0.0F);
    }

    public static @Nullable Hold next(ServerPlayer player, boolean automatic, @Nullable Hold old) {
        if (!player.isAlive()) { MANUAL.remove(player); return null; }
        if (!eligible(player)) return null;
        Override manual = MANUAL.get(player);
        if (manual != null) return manual.hold();
        if (!automatic) return null;
        return old == null ? capture(player) : old;
    }

    public static void manual(ServerPlayer player, @Nullable Hold hold) { MANUAL.put(player, new Override(hold)); }
    public static void auto(ServerPlayer player) { MANUAL.remove(player); }
    public static void requested(Player player, Pose pose) { if (!player.level().isClientSide) REQUESTED.put(player, pose); }
    public static Pose requested(Player player) { return REQUESTED.getOrDefault(player, player.getPose()); }
    public static void clear() { MANUAL.clear(); REQUESTED.clear(); }

    public static @Nullable Hold effective(LivingEntity entity) {
        if (!(entity instanceof Player player) || !eligible(player)) return null;
        Hold hold = PlayerLimbPoses.get(player).posture();
        return hold != null && player.getPose() == hold.pose() ? hold : null;
    }
    private PlayerPostures() {}
}
