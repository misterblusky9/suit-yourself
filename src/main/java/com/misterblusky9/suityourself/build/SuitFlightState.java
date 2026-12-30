package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.network.SuitControlPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.Map;
import java.util.WeakHashMap;

public final class SuitFlightState {
    private static final Map<Player, State> SERVER = new WeakHashMap<>(), CLIENT = new WeakHashMap<>();
    private static final class State {
        boolean flight, input, walking, falling, supported, rising;
        int groundTicks, airTicks, walkTicks, fallTicks, contactTicks;
        long inputTick = Long.MIN_VALUE;
        Vec3 position;
    }
    private static State state(Player p) { return (p.level().isClientSide ? CLIENT : SERVER).computeIfAbsent(p, ignored -> new State()); }
    public static boolean flight(Player p) { return SuitDynamics.active(p) && state(p).flight; }
    public static boolean grounded(Player p) { return state(p).supported; }
    public static boolean airborne(Player p) { return state(p).airTicks >= 3 && SuitDynamics.eligible(p); }
    public static boolean walking(Player p) { return state(p).walking; }
    public static boolean falling(Player p) { return state(p).falling; }
    public static boolean rising(Player p) { return state(p).rising; }
    public static boolean upright(Player p) {
        var pose = BodyPoses.get(p);
        return pose != null ? SuitDynamics.upright(pose, 20)
                : !p.isVisuallySwimming() && (!p.isFallFlying() || SuitDynamics.active(p));
    }
    public static void input(ServerPlayer p, boolean moving) {
        State s = state(p); s.input = moving; s.inputTick = p.level().getGameTime();
    }
    public static void receive(Player p, boolean flight) { state(p).flight = flight; }
    private static void setFlight(ServerPlayer p, State s, boolean value) {
        if (s.flight == value) return;
        s.flight = value;
        if (!value && SuitDynamics.active(p) && p.isFallFlying()) p.stopFallFlying();
        PacketDistributor.sendToPlayer(p, new SuitControlPayload(value ? SuitControlPayload.FLIGHT_ON : SuitControlPayload.FLIGHT_OFF));
    }
    public static void requestFlight(ServerPlayer p) {
        if (SuitDynamics.active(p) && SuitDynamics.eligible(p) && !p.onGround()) setFlight(p, state(p), true);
    }
    public static void toggle(ServerPlayer p) {
        if (!SuitDynamics.active(p) || !SuitDynamics.eligible(p)) return;
        State s = state(p);
        if (s.flight || !p.onGround()) setFlight(p, s, !s.flight);
    }
    public static void tick(ServerPlayer p) {
        State s = state(p);
        boolean contact = p.onGround() && upright(p) && SuitDynamics.upright(BodyPoses.get(p), 10);
        s.groundTicks = contact ? Math.min(3, s.groundTicks + 1) : Math.max(0, s.groundTicks - 1);
        if (s.groundTicks == 3) s.supported = true;
        else if (s.groundTicks == 0) s.supported = false;
        s.airTicks = !p.onGround() ? Math.min(3, s.airTicks + 1) : 0;
        s.contactTicks = p.onGround() ? Math.min(3, s.contactTicks + 1) : 0;
        if (!SuitDynamics.active(p) || !SuitDynamics.eligible(p) || s.contactTicks >= 3)
            setFlight(p, s, false);
        if (SuitDynamics.active(p) && !s.flight && p.isFallFlying()) p.stopFallFlying();
        boolean glide = p.isFallFlying();
        Vec3 pos = p.position();
        Vec3 movement = s.position == null ? Vec3.ZERO : pos.subtract(s.position);
        s.position = pos;
        s.rising = movement.y > .01;
        boolean intentional = s.input && s.inputTick != Long.MIN_VALUE && p.level().getGameTime() - s.inputTick <= 30;
        boolean walking = s.supported && upright(p) && intentional && PlayerLimbPoses.get(p).speed() > .01
                && !p.isSprinting() && !p.isShiftKeyDown() && !p.isSwimming() && !p.isVisuallyCrawling();
        s.walkTicks = walking && movement.horizontalDistanceSqr() > 1e-5 ? 5 : Math.max(0, s.walkTicks - 1);
        s.walking = walking && s.walkTicks > 0;
        boolean falling = !p.onGround() && SuitDynamics.eligible(p) && !s.flight && !glide && movement.y < -.08;
        s.fallTicks = falling ? Math.min(3, s.fallTicks + 1) : 0;
        s.falling = s.fallTicks >= 3;
    }
    private SuitFlightState() {}
}
