package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.item.PhysicsHarnessItem;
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
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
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

    private static final double SETTLE = 0.35D;
    private static final double SETTLED = Math.cos(Math.toRadians(1.0D) / 2.0D);
    private static final double SETTLED_GLIDING = Math.cos(Math.toRadians(10.0D) / 2.0D);
    private static final double MAX_SPIN_CHANGE = 1.0D;
    private static final long BUILDS_STALE_TICKS = 20L;
    private static final int JUMP_TICKS = 12;
    private static final double LONGEST_FRAME = 0.1D;
    private static final float MOUSE_DEGREES = 0.15F;
    private static final double SPIN_DRAG = 0.1D;
    private static @Nullable Quaterniond orientation;
    private static final Vector3d momentum = new Vector3d();
    private static final Matrix3d builds = new Matrix3d().zero();
    private static double share = 1.0D;
    private static long buildsTick = Long.MIN_VALUE;
    private static boolean announced;
    private static final Map<Entity, HarnessView> views = new WeakHashMap<>();
    private static boolean airborne;
    private static int airTicks;
    private static boolean enabled = true;
    private static boolean toggleHeld;

    public static void register(RegisterKeyMappingsEvent event) {
        event.register(TOGGLE_PHYSICS);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) {
            reset();
            return;
        }
        boolean worn = PhysicsHarnessItem.worn(player);
        boolean pressed = false;
        while (TOGGLE_PHYSICS.consumeClick()) pressed = true;
        if (pressed && !toggleHeld && worn) {
            enabled = !enabled;
            player.displayClientMessage(Component.translatable(enabled
                    ? "suityourself.message.harness_physics_enabled" : "suityourself.message.harness_physics_disabled"), true);
        }
        toggleHeld = TOGGLE_PHYSICS.isDown();
        airTicks = free(player) ? airTicks + 1 : 0;
        airborne = worn && enabled && airTicks > 0;
        if (!worn) {
            if (orientation != null) orientation = null;
            publish(player);
            return;
        }
        if (airborne) {
            if (orientation == null) {
                orientation = player.isFallFlying() ? prone(player) : BodyPoses.upright(player.yBodyRot);
                momentum.zero();
            }
            expire(player);
            momentum.div(1.0D + SPIN_DRAG);
            turn(player);
        } else if (orientation != null) {
            boolean gliding = player.isFallFlying();
            double yaw = gliding ? player.getYRot() : BodyPoses.heading(orientation, player.yBodyRot);
            Quaterniond target = gliding ? prone(player) : BodyPoses.upright(yaw);
            orientation.slerp(target, SETTLE).normalize();
            momentum.zero();
            if (Math.abs(orientation.dot(target)) > (gliding ? SETTLED_GLIDING : SETTLED)) {
                orientation = null;
                player.yBodyRot = (float) yaw;
                player.yBodyRotO = (float) yaw;
            }
        }
        publish(player);
    }

    public static void spin(LocalPlayer player, HardPointPushPayload payload, Vector3dc velocity, double[] fractions,
                            boolean gliding) {
        HardPointPushPayload.Spin spin = payload.spin();
        if (orientation == null || !spin.present()) return;
        builds.set(spin.inertia());
        share = spin.share();
        buildsTick = player.level().getGameTime();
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
        if (gliding) {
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

    public static void acceptPose(BodyPosePayload payload) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) return;
        Entity entity = minecraft.level.getEntity(payload.entity());
        if (!(entity instanceof Player) || entity == minecraft.player) return;
        BodyPoses.set(entity, payload.orientation());
        entity.setPos(entity.getX(), entity.getY(), entity.getZ());
    }

    public static boolean drifting(LocalPlayer player) {
        return airborne && airTicks > JUMP_TICKS && player == Minecraft.getInstance().player && free(player);
    }

    public static boolean look(LocalPlayer player, double yRot, double xRot) {
        HarnessView view = views.get(player);
        if (view == null || player.isPassenger() || Minecraft.getInstance().getCameraEntity() != player) return false;
        float yawInput = (float) yRot * MOUSE_DEGREES;
        float pitchInput = (float) xRot * MOUSE_DEGREES;
        view.accept(player.getYRot(), player.getXRot());
        view.turn(yawInput, pitchInput, player.isFallFlying());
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
        Minecraft minecraft = Minecraft.getInstance();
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
        if (pose != null && (airborne || entity != minecraft.player)) view.follow(pose, seconds);
        else if (view.level(seconds) && pose == null) views.remove(entity);
        event.setRoll(event.getRoll() + (float) view.roll());
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    private static boolean free(LocalPlayer player) {
        return player.isAlive() && !player.onGround() && !player.isPassenger() && !player.getAbilities().flying
                && !player.isInWater() && !player.isInLava() && !player.onClimbable() && !player.isSleeping()
                && !player.isSpectator();
    }

    private static Quaterniond prone(LocalPlayer player) {
        return BodyPoses.upright(player.getYRot()).rotateX(Math.toRadians(90.0D + player.getXRot()));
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
        double scale = BodyPoses.scale(player);
        double width = BodyPoses.STANDING_WIDTH * scale;
        double height = BodyPoses.STANDING_HEIGHT * scale;
        boolean fresh = fresh(player);
        double body = body(player);
        Matrix3d local = new Matrix3d().scaling(
                (height * height + width * width) / 12.0D * body,
                (2.0D * width * width) / 12.0D * body,
                (width * width + height * height) / 12.0D * body);
        if (fresh) local.add(builds);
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
        boolean active = orientation != null;
        BodyPoses.set(player, orientation);
        if (active || announced) player.setPos(player.getX(), player.getY(), player.getZ());
        if (!active && !announced) return;
        PacketDistributor.sendToServer(new BodyPosePayload(player.getId(), orientation == null ? null : new Quaterniond(orientation)));
        announced = active;
    }

    private static void reset() {
        orientation = null;
        momentum.zero();
        builds.zero();
        share = 1.0D;
        buildsTick = Long.MIN_VALUE;
        announced = false;
        airborne = false;
        airTicks = 0;
        views.clear();
    }

    private PhysicsHarnessClient() {}
}
