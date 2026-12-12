package com.misterblusky9.suityourself.build;

import com.misterblusky9.pym.api.Pym;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Quaterniondc;
import org.joml.Vector3d;
import org.joml.Vector3dc;

import java.util.Map;
import java.util.WeakHashMap;

public final class WearerRig {
    public static final double PLAYER_MODEL = 0.9375;
    private static final double MODEL_LIFT = 1.501;
    private static final double CROUCH_DROP = 2.0 / 16.0;
    private static final float PI = (float) Math.PI;
    private static final Map<LivingEntity, double[]> SWINGS = new WeakHashMap<>();

    public record State(Vector3dc feet, double bodyYaw, double headYaw, double pitch, double swing, double swingAmount,
                        double age, boolean crouching, boolean riding, boolean mainItem, boolean offItem,
                        HumanoidArm mainArm, double modelScale, double entityScale, boolean unusual, boolean still,
                        @Nullable Limbs limbs, double leanPitch, double leanRoll, boolean lowered,
                        @Nullable Quaterniondc orientation) {
        public static State rest(Vector3dc feet, double yaw, double scale) {
            return posed(feet, yaw, 0.0, 0.0, scale, null);
        }

        public static State posed(Vector3dc feet, double yaw, double headYaw, double pitch, double scale,
                                  @Nullable Limbs limbs) {
            return new State(feet, yaw, yaw + headYaw, pitch, 0.0, 0.0, 0.0, false, false, false, false,
                    HumanoidArm.RIGHT, scale, scale, false, true, limbs, 0.0, 0.0, false, null);
        }

        public static State of(LivingEntity wearer, float partialTick) {
            boolean client = wearer.level().isClientSide;
            double entity = client ? Pym.entities().renderScale(wearer, partialTick) : Pym.entities().scaleOf(wearer);
            if (!Double.isFinite(entity) || entity <= 0.0) entity = 1.0;
            double swing;
            double amount;
            double[] tracked = !client && wearer instanceof Player ? SWINGS.get(wearer) : null;
            if (tracked != null) {
                swing = tracked[2];
                amount = Math.min(tracked[3], 1.0);
            } else {
                swing = wearer.walkAnimation.position(partialTick);
                amount = Math.min(wearer.walkAnimation.speed(partialTick), 1.0F);
            }
            Vec3 feet = wearer.getPosition(partialTick);
            double pitch = wearer.getViewXRot(partialTick);
            double leanPitch = 0.0;
            double leanRoll = 0.0;
            boolean lowered = false;
            if (wearer.isFallFlying()) {
                double ticks = wearer.getFallFlyingTicks() + partialTick;
                if (!wearer.isAutoSpinAttack()) leanPitch = Mth.clamp(ticks * ticks / 100.0, 0.0, 1.0) * (-90.0 - pitch);
                Vec3 view = wearer.getViewVector(partialTick);
                Vec3 motion = tracked != null ? new Vec3(tracked[4], 0.0, tracked[5]) : wearer.getDeltaMovement();
                double moving = motion.horizontalDistanceSqr();
                double facing = view.horizontalDistanceSqr();
                if (moving > 0.0 && facing > 0.0) {
                    double cos = Mth.clamp((motion.x * view.x + motion.z * view.z) / Math.sqrt(moving * facing), -1.0, 1.0);
                    leanRoll = Math.signum(motion.x * view.z - motion.z * view.x) * Math.acos(cos);
                }
                if (wearer.getFallFlyingTicks() > 4) pitch = -45.0;
            } else {
                float swim = wearer.getSwimAmount(partialTick);
                if (swim > 0.0F) {
                    boolean water = wearer.isInWater()
                            || wearer.isInFluidType((type, height) -> wearer.canSwimInFluidType(type));
                    leanPitch = Mth.lerp(swim, 0.0, water ? -90.0 - wearer.getXRot() : -90.0);
                    lowered = wearer.isVisuallySwimming();
                    if (lowered) pitch = Mth.rotLerp(swim, (float) pitch, -45.0F);
                }
            }
            float freedom = BodyPoses.headFreedom(wearer, partialTick);
            double bodyYaw = Mth.rotLerp(partialTick, wearer.yBodyRotO, wearer.yBodyRot);
            double headYaw = Mth.rotLerp(partialTick, wearer.yHeadRotO, wearer.yHeadRot);
            if (freedom < 1.0F) {
                headYaw = bodyYaw + Mth.wrapDegrees(headYaw - bodyYaw) * freedom;
                if (!wearer.isFallFlying() || wearer.getFallFlyingTicks() <= 4) pitch *= freedom;
            }
            boolean unusual = wearer.isFallFlying() || wearer.isVisuallySwimming() || wearer.isSleeping()
                    || wearer.isAutoSpinAttack();
            return new State(new Vector3d(feet.x, feet.y, feet.z),
                    bodyYaw, headYaw, pitch, swing, amount, wearer.tickCount + partialTick,
                    wearer.isCrouching(), wearer.isPassenger() && wearer.getVehicle() != null
                            && wearer.getVehicle().shouldRiderSit(),
                    !wearer.getMainHandItem().isEmpty(), !wearer.getOffhandItem().isEmpty(), wearer.getMainArm(),
                    (wearer instanceof Player ? PLAYER_MODEL : 1.0) * entity, entity, unusual, false, null,
                    leanPitch, leanRoll, lowered, BodyPoses.get(wearer, partialTick));
        }
    }

    public record Limbs(double rightSwing, double rightRaise, double leftSwing, double leftRaise,
                        double rightLegSwing, double rightLegRaise, double leftLegSwing, double leftLegRaise) {}

    public static void track(LivingEntity wearer) {
        if (wearer.level().isClientSide) return;
        double[] state = SWINGS.computeIfAbsent(wearer, ignored -> new double[] {wearer.getX(), wearer.getZ(), 0, 0, 0, 0});
        state[4] = wearer.getX() - state[0];
        state[5] = wearer.getZ() - state[1];
        double moved = Math.hypot(state[4], state[5]);
        state[0] = wearer.getX();
        state[1] = wearer.getZ();
        double target = wearer.isPassenger() ? 0.0 : Math.min(moved * 4.0, 1.0);
        state[3] += (target - state[3]) * 0.4;
        state[2] += state[3];
    }

    private record PartPose(double x, double y, double z, double xRot, double yRot, double zRot) {}

    private static PartPose part(State state, Bone.Part part, @Nullable HumanoidArm arm) {
        boolean crouch = state.crouching();
        double walk = state.swing() * 0.6662;
        double amount = state.swingAmount();
        return switch (part) {
            case HEAD -> new PartPose(0.0, crouch ? 4.2 : 0.0, 0.0, Math.toRadians(state.pitch()),
                    Math.toRadians(Mth.wrapDegrees(state.headYaw() - state.bodyYaw())), 0.0);
            case BODY -> new PartPose(0.0, crouch ? 3.2 : 0.0, 0.0, crouch ? 0.5 : 0.0, 0.0, 0.0);
            case RIGHT_ARM -> arm(state, HumanoidArm.RIGHT, Math.cos(walk + PI) * amount);
            case LEFT_ARM -> arm(state, HumanoidArm.LEFT, Math.cos(walk) * amount);
            case HAND -> {
                HumanoidArm side = arm == null ? state.mainArm() : arm;
                yield arm(state, side, (side == HumanoidArm.LEFT ? Math.cos(walk) : Math.cos(walk + PI)) * amount);
            }
            case RIGHT_LEG -> leg(state, HumanoidArm.RIGHT, Math.cos(walk) * 1.4 * amount);
            case LEFT_LEG -> leg(state, HumanoidArm.LEFT, Math.cos(walk + PI) * 1.4 * amount);
        };
    }

    private static PartPose arm(State state, HumanoidArm side, double xRot) {
        boolean right = side == HumanoidArm.RIGHT;
        Limbs limbs = state.limbs();
        if (limbs != null) {
            Vector3d turn = limbRotation(right ? limbs.rightSwing() : limbs.leftSwing(),
                    right ? limbs.rightRaise() : limbs.leftRaise(), right);
            return new PartPose(right ? -5.0 : 5.0, 2.0, 0.0, turn.x, turn.y, turn.z);
        }
        double zRot = 0.0;
        if (state.riding()) xRot += -PI / 5.0;
        boolean holds = side == state.mainArm() ? state.mainItem() : state.offItem();
        if (holds) xRot = xRot * 0.5 - PI / 10.0;
        if (state.crouching()) xRot += 0.4;
        double bob = state.still() ? 0.0 : Math.cos(state.age() * 0.09) * 0.05 + 0.05;
        double sway = state.still() ? 0.0 : Math.sin(state.age() * 0.067) * 0.05;
        zRot += right ? bob : -bob;
        xRot += right ? sway : -sway;
        return new PartPose(right ? -5.0 : 5.0, state.crouching() ? 5.2 : 2.0, 0.0, xRot, 0.0, zRot);
    }

    private static PartPose leg(State state, HumanoidArm side, double xRot) {
        boolean right = side == HumanoidArm.RIGHT;
        Limbs limbs = state.limbs();
        if (limbs != null) {
            Vector3d turn = limbRotation(right ? limbs.rightLegSwing() : limbs.leftLegSwing(),
                    right ? limbs.rightLegRaise() : limbs.leftLegRaise(), right);
            return new PartPose(right ? -1.9 : 1.9, 12.0, 0.1, turn.x, turn.y, turn.z);
        }
        double yRot = 0.0;
        double zRot = 0.0;
        if (state.riding()) {
            xRot = -1.4137167;
            yRot = right ? PI / 10.0 : -PI / 10.0;
            zRot = right ? 0.07853982 : -0.07853982;
        }
        return new PartPose(right ? -1.9 : 1.9, state.crouching() ? 12.2 : 12.0, state.crouching() ? 4.0 : 0.1,
                xRot, yRot, zRot);
    }

    public static Vector3d limbRotation(double swing, double raise, boolean right) {
        double x = Math.toRadians(swing);
        double z = Math.toRadians(right ? raise : -raise);
        double angle = Math.hypot(x, z);
        if (angle < 1.0E-9) return new Vector3d();
        return new Quaterniond().fromAxisAngleRad(x / angle, 0.0, z / angle, angle).getEulerAnglesZYX(new Vector3d());
    }

    public static Matrix4d bone(State state, Bone.Part part, @Nullable HumanoidArm arm) {
        PartPose pose = part(state, part, arm);
        Vector3dc feet = state.feet();
        Matrix4d matrix = new Matrix4d()
                .translation(feet.x(), feet.y() - (state.crouching() ? CROUCH_DROP * state.entityScale() : 0.0), feet.z());
        if (state.orientation() != null) {
            double pivot = BodyPoses.PIVOT * state.entityScale();
            matrix.translate(0.0, pivot, 0.0).rotate(state.orientation()).rotateY(Math.PI).translate(0.0, -pivot, 0.0);
        } else {
            matrix.rotateY(Math.toRadians(180.0 - state.bodyYaw()))
                    .rotateX(Math.toRadians(state.leanPitch()))
                    .rotateY(state.leanRoll())
                    .translate(0.0, state.lowered() ? -state.entityScale() : 0.0, state.lowered() ? 0.3 * state.entityScale() : 0.0);
        }
        matrix.scale(-1.0, -1.0, 1.0)
                .scale(state.modelScale())
                .translate(0.0, -MODEL_LIFT, 0.0)
                .translate(pose.x() / 16.0, pose.y() / 16.0, pose.z() / 16.0)
                .rotateZYX(pose.zRot(), pose.yRot(), pose.xRot());
        if (part == Bone.Part.HAND) {
            boolean left = (arm == null ? state.mainArm() : arm) == HumanoidArm.LEFT;
            matrix.rotateX(Math.toRadians(-90.0)).rotateY(Math.toRadians(180.0))
                    .translate((left ? -1.0 : 1.0) / 16.0, 0.125, -0.625);
        }
        return matrix;
    }

    public static Pose3d frame(State state, Bone bone, @Nullable HumanoidArm arm, Vector3dc rotationPoint,
                               double gridScale) {
        Matrix4d matrix = bone(state, bone.part(), arm);
        Vector3d centre = bone.centrePixels().div(16.0);
        matrix.translate(centre);
        if (bone.part() != Bone.Part.HAND) matrix.rotateZ(Math.PI);
        matrix.rotate(bone.facing().turn());
        Pose3d pose = new Pose3d();
        pose.rotationPoint().set(rotationPoint);
        matrix.transformPosition(pose.position().set(0.0, 0.0, 0.0));
        pose.orientation().set(matrix.getUnnormalizedRotation(new Quaterniond()).normalize());
        pose.scale().set(gridScale * state.modelScale());
        return pose;
    }

    public static void forget(LivingEntity wearer) {
        SWINGS.remove(wearer);
    }

    private WearerRig() {}
}
