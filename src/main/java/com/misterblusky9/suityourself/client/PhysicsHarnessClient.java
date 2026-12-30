package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourselfConfig;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.build.SuitDynamics;
import com.misterblusky9.suityourself.build.SuitFlightState;
import com.misterblusky9.suityourself.network.SuitControlPayload;
import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.build.PlayerPostures;
import com.misterblusky9.suityourself.build.PostureStabilizer;
import com.misterblusky9.suityourself.network.BodyPosePayload;
import com.misterblusky9.suityourself.network.HardPointPushPayload;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class PhysicsHarnessClient {
    public static final KeyMapping TOGGLE_PHYSICS = new KeyMapping("key.suityourself.toggle_harness_physics",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_LEFT_ALT, "key.categories.suityourself");

    public static final KeyMapping TOGGLE_FLIGHT = new KeyMapping("key.suityourself.toggle_suit_flight",
            KeyConflictContext.IN_GAME, InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_UNKNOWN, "key.categories.suityourself");
    private static boolean movingInput, jumpHeld;
    private static final double MAX_SPIN_CHANGE = 1.0D;
    private static final long BUILDS_STALE_TICKS = 20L;
    private static final double LONGEST_FRAME = 0.1D;
    private static final float MOUSE_DEGREES = 0.15F;
    private static @Nullable Quaterniond orientation;
    private static final Vector3d momentum = new Vector3d();
    private static final Matrix3d builds = new Matrix3d().zero();
    private static double share = 1.0D;
    private static long buildsTick = Long.MIN_VALUE;
    private static boolean announced;
    private static final Map<Entity, HarnessView> views = new WeakHashMap<>();
    private static boolean airborne;
    private static double support = 1.0;
    private static double stance = 1.0;
    private static double steadiness = 1.0;
    private static int airTicks;
    private static @Nullable LocalPlayer supportPlayer;
    private static boolean enabled = true;
    private static boolean toggleHeld;

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_PHYSICS);
        event.register(TOGGLE_FLIGHT);
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof LocalPlayer player) || player != Minecraft.getInstance().player) return;
        HarnessCamera.tick(player);
        boolean worn = SuitDynamics.active(player);
        boolean pressed = false;
        while (TOGGLE_PHYSICS.consumeClick()) pressed = true;
        if (pressed && !toggleHeld && worn) {
            enabled = !enabled;
            player.displayClientMessage(Component.translatable(enabled
                    ? "suityourself.message.harness_physics_enabled" : "suityourself.message.harness_physics_disabled"), true);
        }
        toggleHeld = TOGGLE_PHYSICS.isDown();
        ensurePlayer(player);
        boolean moving = Math.abs(player.input.forwardImpulse) + Math.abs(player.input.leftImpulse) > .001F;
        if (moving != movingInput || player.tickCount % 20 == 0) {
            movingInput = moving;
            PacketDistributor.sendToServer(new SuitControlPayload(moving ? SuitControlPayload.INPUT_ON : SuitControlPayload.INPUT_OFF));
        }
        while (TOGGLE_FLIGHT.consumeClick()) if (worn && SuitDynamics.eligible(player))
            PacketDistributor.sendToServer(new SuitControlPayload(SuitControlPayload.TOGGLE_FLIGHT));
        support = SuitDynamics.support(support, player.onGround());
        airborne = worn && enabled && free(player);
        airTicks = free(player) ? airTicks + 1 : 0;
        steadiness = SuitDynamics.steadiness(steadiness, airTicks);
        boolean jump = Minecraft.getInstance().options.keyJump.isDown();
        if (jump && !jumpHeld && airborne && airTicks > 1)
            PacketDistributor.sendToServer(new SuitControlPayload(SuitControlPayload.TOGGLE_FLIGHT));
        jumpHeld = jump;
        boolean flight = airborne && SuitFlightState.flight(player);
        stance = SuitDynamics.support(stance, SuitDynamics.upright(orientation, 45));
        if (!worn || !enabled || !SuitDynamics.eligible(player)) {
            orientation = null;
            momentum.zero();
            if (!worn) { builds.zero(); share = 1; buildsTick = Long.MIN_VALUE; }
            publish(player);
            return;
        }
        expire(player);
        var snapshot = PlayerLimbPoses.get(player);
        var torso = snapshot.part(PlayerLimbPoses.TORSO);
        if (!flight && torso != null && torso.frame() == PlayerLimbPoses.TorsoFrame.LOOK_VECTOR) torso = null;
        boolean groundRelease = SuitDynamics.landingReady(player.onGround(), support, orientation, 0, torso, snapshot.posture() != null);
        if (orientation == null && (airborne || torso != null && !groundRelease)) {
            orientation = initial(player);
            momentum.zero();
        }
        if (orientation != null) {
            momentum.div(1.0 + PostureStabilizer.PASSIVE_SPIN_DRAG + 0.4 * support);
            stabilize(player, flight);
            turn(player);
            double spin = inertia(player).invert().transform(new Vector3d(momentum)).length();
            if (SuitDynamics.landingReady(player.onGround(), support, orientation, spin, torso, snapshot.posture() != null)) {
                orientation = null;
                momentum.zero();
                player.yBodyRotO = player.yBodyRot = player.getYRot();
            }
        }
        publish(player);
    }

    public static void spin(LocalPlayer player, HardPointPushPayload payload, Vector3dc velocity, double[] fractions,
                            boolean aeroActive) {
        ensurePlayer(player);
        HardPointPushPayload.Spin spin = payload.spin();
        if (!spin.present()) return;
        builds.set(spin.inertia());
        share = spin.share();
        buildsTick = player.level().getGameTime();
        if (!enabled || !SuitDynamics.active(player) || !SuitDynamics.eligible(player)) return;
        if (orientation == null) {
            Vector3d torque = new Vector3d(spin.torque());
            for (int i = 0; i < payload.thrusts().size(); i++) {
                var thrust = payload.thrusts().get(i);
                torque.add(new Vector3d(thrust.arm()).cross(new Vector3d(thrust.push()).mul(fractions[i])));
            }
            if (aeroActive) {
                Matrix3d frame = new Matrix3d().set(initial(player));
                torque.sub(new Matrix3d(frame).mul(spin.drag()).mul(new Matrix3d(frame).transpose()).transform(new Vector3d(velocity)))
                        .sub(frame.transform(new Vector3d(spin.lift())).mul(velocity.length()));
            }
            if (player.onGround() && torque.lengthSquared() < 1.0E-10) return;
            orientation = initial(player);
            momentum.zero();
        }
        Matrix3d world = new Matrix3d().set(orientation);
        Matrix3d body = new Matrix3d(world).transpose();
        Vector3d impulse = new Vector3d(spin.torque());
        List<HardPointPushPayload.Thrust> thrusts = payload.thrusts();
        for (int i = 0; i < thrusts.size(); i++) {
            HardPointPushPayload.Thrust thrust = thrusts.get(i);
            impulse.add(new Vector3d(thrust.arm()).cross(new Vector3d(thrust.push()).mul(fractions[i])));
        }
        Matrix3d inertia = inertia(player);
        Matrix3d system = new Matrix3d(inertia);
        Vector3d total = new Vector3d(momentum).add(impulse);
        if (aeroActive) {
            Matrix3d drag = new Matrix3d(world).mul(spin.drag()).mul(body);
            total.sub(drag.transform(new Vector3d(velocity)))
                    .sub(world.transform(new Vector3d(spin.lift())).mul(velocity.length()));
            system.sub(new Matrix3d(world).mul(spin.spin()).mul(body));
        }
        Vector3d before = new Matrix3d(inertia).invert().transform(new Vector3d(momentum));
        Vector3d after = new Matrix3d(system).invert().transform(total);
        if (!before.isFinite() || !after.isFinite()) return;
        Vector3d change = after.sub(before);
        double size = change.length();
        if (size > MAX_SPIN_CHANGE) change.mul(MAX_SPIN_CHANGE / size);
        Vector3d turned = inertia.transform(before.add(change));
        if (turned.isFinite()) momentum.set(turned);
    }

    public static void acceptControl(SuitControlPayload payload) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return;
        if (payload.action() == SuitControlPayload.FLIGHT_OFF || payload.action() == SuitControlPayload.FLIGHT_ON) {
            boolean active = payload.action() == SuitControlPayload.FLIGHT_ON;
            SuitFlightState.receive(player, active);
            player.displayClientMessage(Component.translatable(active ? "suityourself.message.suit_flight_on" : "suityourself.message.suit_flight_off"), true);
        }
    }

    public static void acceptPose(BodyPosePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        Entity entity = minecraft.level.getEntity(payload.entity());
        if (!(entity instanceof Player)) return;
        if (entity == minecraft.player) {
            BodyPoses.CollisionResult result = BodyPoses.resolve(minecraft.player, payload.orientation());
            orientation = result.orientation();
            momentum.zero();
            BodyPoses.set(entity, orientation);
            entity.setPos(entity.getX(), entity.getY(), entity.getZ());
            return;
        }
        BodyPoses.set(entity, payload.orientation());
        entity.setPos(entity.getX(), entity.getY(), entity.getZ());
    }

    public static double airControl(LocalPlayer player) {
        if (!enabled || player != Minecraft.getInstance().player || !SuitDynamics.active(player)
                || !SuitDynamics.eligible(player)) return 1.0D;
        ensurePlayer(player);
        if (player.onGround() && !SuitDynamics.upright(orientation, 20)) return 0;
        if (!player.onGround() && SuitFlightState.flight(player)) return 0;
        return SuitDynamics.locomotion(steadiness, gyro(player));
    }

    private static double gyro(LocalPlayer player) {
        if (!fresh(player) && SuitDynamics.hasBuiltArmor(player)) return 0;
        return SuitDynamics.gyro(body(player), PlayerLimbPoses.get(player));
    }

    private static Quaterniond initial(LocalPlayer player) {
        var hold = PlayerPostures.effective(player);
        Quaterniond base = BodyPoses.upright(player.yBodyRot);
        if (hold != null) base.rotateX(Math.toRadians(-hold.pitch()));
        return base.normalize();
    }

    private static void stabilize(LocalPlayer player, boolean flight) {
        if (!fresh(player) && SuitDynamics.hasBuiltArmor(player)) return;
        var state = PlayerLimbPoses.get(player);
        var budget = SuitDynamics.gyroBudget(body(player), state);
        if (budget.natural() <= 0 && budget.driven() <= 0) return;
        Matrix3d inertia = inertia(player);
        Vector3d omega = new Matrix3d(inertia).invert().transform(new Vector3d(momentum));
        if (!omega.isFinite()) return;
        double scale = BodyPoses.scale(player);
        double limit = PostureStabilizer.BARE_IMPULSE * scale * scale;
        boolean locked = HarnessCamera.locked(player);
        var hold = PlayerPostures.effective(player);
        PostureStabilizer.Target natural = hold != null
                ? new PostureStabilizer.Target(BodyPoses.upright(BodyPoses.heading(orientation, player.getYRot()))
                        .rotateX(Math.toRadians(-hold.pitch())), 1)
                : locked && airborne ? new PostureStabilizer.Target(new Quaterniond(orientation), 1)
                : PostureStabilizer.mobilityTarget(orientation, support, flight, player.getYRot(), player.getXRot());
        Quaterniond recorded = new Quaterniond(orientation);
        if (budget.driven() > 0) {
            var torso = state.part(PlayerLimbPoses.TORSO);
            if (torso.frame() == PlayerLimbPoses.TorsoFrame.LOOK_VECTOR) {
                if (!(locked && airborne)) recorded = PostureStabilizer.mobilityTarget(orientation, support,
                        flight, player.getYRot(), player.getXRot()).orientation();
            } else recorded = PostureStabilizer.recordedTarget(orientation, torso, player.getYRot(), player.getXRot());
        }
        momentum.add(PostureStabilizer.sharedImpulse(orientation, natural, recorded, inertia,
                omega, PostureStabilizer.RATE, limit, budget));
    }

    public static boolean look(LocalPlayer player, double yRot, double xRot) {
        if (HarnessCamera.active(player)) return HarnessCamera.turn(player, yRot, xRot);
        HarnessView view = views.get(player);
        if (view == null || player.isPassenger() || Minecraft.getInstance().getCameraEntity() != player) return false;
        float yawInput = (float) yRot * MOUSE_DEGREES;
        float pitchInput = (float) xRot * MOUSE_DEGREES;
        view.accept(player.getYRot(), player.getXRot());
        view.turn(yawInput, pitchInput, stance);
        float yawChange = (float) view.yaw() - player.getYRot();
        float pitchChange = (float) view.pitch() - player.getXRot();
        player.setYRot((float) view.yaw());
        player.setXRot((float) view.pitch());
        player.yRotO += yawChange;
        player.xRotO = Mth.clamp(player.xRotO + pitchChange, -90.0F, 90.0F);
        player.yBob += yawChange - yawInput;
        player.yBobO += yawChange - yawInput;
        player.xBob += pitchChange - pitchInput;
        player.xBobO += pitchChange - pitchInput;
        return true;
    }

    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        Entity entity = event.getCamera().getEntity();
        if (!(entity instanceof Player)) return;
        if (!SuitYourselfConfig.suitCamera()) {
            views.clear();
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (entity == minecraft.player && HarnessCamera.active(entity)) {
            views.remove(entity);
            HarnessCamera.angles(event, minecraft.player);
            return;
        }
        float partialTick = (float) event.getPartialTick();
        float yaw = entity.getViewYRot(partialTick);
        float pitch = entity.getViewXRot(partialTick);
        Quaterniond pose = BodyPoses.get(entity, partialTick);
        HarnessView view = views.get(entity);
        if (view == null) {
            if (pose == null) return;
            view = new HarnessView(yaw, pitch);
            views.put(entity, view);
        }
        double elapsed = view.elapsed(System.nanoTime());
        double seconds = minecraft.isPaused() ? 0.0D : Math.min(elapsed, LONGEST_FRAME);
        view.accept(yaw, pitch);
        if (pose != null) view.follow(pose, seconds);
        else if (view.level(seconds) && pose == null) views.remove(entity);
        event.setRoll(event.getRoll() + (float) view.roll());
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private static boolean free(LocalPlayer player) {
        return SuitDynamics.eligible(player) && !player.onGround();
    }

    private static void expire(LocalPlayer player) {
        if (buildsTick == Long.MIN_VALUE || fresh(player)) return;
        Vector3d omega = inertia(player).invert().transform(new Vector3d(momentum));
        buildsTick = Long.MIN_VALUE;
        builds.zero();
        share = 1.0D;
        Vector3d kept = inertia(player).transform(omega);
        momentum.set(kept.isFinite() ? kept : new Vector3d());
    }

    private static void turn(LocalPlayer player) {
        Matrix3d inverse = inertia(player).invert();
        Vector3d omega = inverse.transform(new Vector3d(momentum));
        double angle = omega.length();
        if (!Double.isFinite(angle) || angle < 1.0E-9D) return;
        orientation.premul(new Quaterniond().fromAxisAngleRad(omega.x / angle, omega.y / angle, omega.z / angle, angle))
                .normalize();
    }

    private static Matrix3d inertia(LocalPlayer player) {
        Matrix3d local = SuitDynamics.bodyInertia(player, body(player));
        if (fresh(player)) local.add(builds);
        Matrix3d rotation = new Matrix3d().set(orientation == null ? BodyPoses.upright(player.yBodyRot) : orientation);
        return new Matrix3d(rotation).mul(local).mul(rotation.transpose());
    }

    private static boolean fresh(LocalPlayer player) {
        return buildsTick != Long.MIN_VALUE && player.level().getGameTime() - buildsTick <= BUILDS_STALE_TICKS;
    }

    private static double body(LocalPlayer player) {
        return fresh(player) ? share : 1.0D;
    }

    private static void publish(LocalPlayer player) {
        BodyPoses.CollisionResult result = BodyPoses.resolve(player, orientation);
        orientation = result.orientation();
        if (result.blocked()) momentum.zero();
        boolean active = orientation != null;
        BodyPoses.set(player, orientation);
        if (active || announced) player.setPos(player.getX(), player.getY(), player.getZ());
        if (!active && !announced) return;
        PacketDistributor.sendToServer(new BodyPosePayload(player.getId(), orientation == null ? null : new Quaterniond(orientation)));
        announced = active;
    }

    private static void ensurePlayer(LocalPlayer player) {
        if (supportPlayer == player) return;
        reset();
        supportPlayer = player;
        support = player.onGround() ? 1.0 : 0.0;
        stance = 1.0;
        steadiness = 1.0;
    }

    private static void reset() {
        orientation = null;
        momentum.zero();
        builds.zero();
        share = 1.0D;
        buildsTick = Long.MIN_VALUE;
        announced = false;
        airborne = false;
        support = 1.0;
        stance = 1.0;
        steadiness = 1.0;
        airTicks = 0;
        movingInput = false;
        jumpHeld = false;
        supportPlayer = null;
        views.clear();
        HarnessCamera.reset();
    }

    private PhysicsHarnessClient() {}
}
