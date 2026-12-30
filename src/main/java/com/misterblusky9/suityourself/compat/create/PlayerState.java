package com.misterblusky9.suityourself.compat.create;

import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import java.util.List;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;

public final class PlayerState extends DisplaySource {
    private static final java.util.Map<ServerPlayer, Integer> JUMPING = new WeakHashMap<>();
    private static final java.util.Map<ServerPlayer, Motion> MOTION = new WeakHashMap<>();
    private static final double STILL_DISTANCE_SQR = 1.0E-6D;
    private static final long STILL_TICKS = 5L;

    private final ToIntFunction<ServerPlayer> reading;

    public PlayerState(ToIntFunction<ServerPlayer> reading) {
        this.reading = reading;
    }

    public int signal(ServerPlayer player) {
        return reading.applyAsInt(player);
    }

    @Override
    public List<MutableComponent> provideText(DisplayLinkContext context, DisplayTargetStats stats) {
        return EMPTY;
    }

    @Override
    public boolean shouldPassiveReset() {
        return false;
    }

    public static boolean jumping(ServerPlayer player) {
        return JUMPING.containsKey(player);
    }

    public static boolean inFlight(ServerPlayer player) {
        return player.getAbilities().flying || (com.misterblusky9.suityourself.build.SuitDynamics.active(player)
                ? com.misterblusky9.suityourself.build.SuitFlightState.flight(player) : player.isFallFlying());
    }

    static int health(ServerPlayer player) {
        float health = Mth.clamp(player.getHealth() / player.getMaxHealth(), 0.0F, 1.0F);
        return health <= 0.0F ? 0 : 1 + Mth.floor(health * 14.0F);
    }

    static boolean walking(ServerPlayer player) {
        if (com.misterblusky9.suityourself.build.SuitDynamics.active(player))
            return com.misterblusky9.suityourself.build.SuitFlightState.walking(player);
        Motion motion = MOTION.get(player);
        boolean moving = motion != null && player.level().getGameTime() - motion.movedAt <= STILL_TICKS;
        return moving && player.onGround() && !player.isSprinting() && !player.isShiftKeyDown()
                && !player.isVisuallyCrawling() && !player.isSwimming() && !inFlight(player);
    }

    static boolean falling(ServerPlayer player) {
        if (com.misterblusky9.suityourself.build.SuitDynamics.active(player))
            return com.misterblusky9.suityourself.build.SuitFlightState.falling(player);
        return !player.onGround() && player.fallDistance > 0.0F && !player.isInWater() && !player.isInLava()
                && !player.onClimbable() && !player.isPassenger() && !inFlight(player);
    }

    static void onJump(LivingEvent.LivingJumpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) JUMPING.put(player, player.tickCount);
    }

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Vec3 position = player.position();
        Motion motion = MOTION.get(player);
        if (motion == null || motion.position.subtract(position).horizontalDistanceSqr() > STILL_DISTANCE_SQR)
            MOTION.put(player, new Motion(position, player.level().getGameTime()));
        if (!JUMPING.containsKey(player)) return;
        int age = player.tickCount - JUMPING.get(player);
        if (player.onGround() && age > 1 || player.isInWater() || player.isPassenger() || inFlight(player)
                || age > 12 || age > 2 && !com.misterblusky9.suityourself.build.SuitFlightState.rising(player)) JUMPING.remove(player);
    }

    private record Motion(Vec3 position, long movedAt) {}
}
