package com.misterblusky9.suityourself.build;

import com.misterblusky9.pym.api.Pym;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3d;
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
    private static final double GUN_DROOP = 0.2;
    private static final double GUN_TURN = 0.1;
    private static final double EYE_HEIGHT = 1.62;
    private static final float PI = (float) Math.PI;
    private static final Map<LivingEntity, double[]> SWINGS = new WeakHashMap<>();
    private static final Map<LivingEntity, State[]> POSED = new WeakHashMap<>();
    private static final Map<LivingEntity, State[]> CLIENT_POSED = new WeakHashMap<>();

    public record State(Vector3dc feet, double bodyYaw, double headYaw, double pitch, double swing, double swingAmount,
                        double age, boolean crouching, boolean riding, boolean mainItem, boolean offItem,
                        HumanoidArm mainArm, double modelScale, double entityScale, boolean unusual, boolean still,
                        @Nullable Limbs limbs, double leanPitch, double leanRoll, boolean lowered,
                        @Nullable Quaterniondc orientation, PlayerLimbPoses.Snapshot driven,
                        @Nullable HumanoidArm aiming, Held held) {
        public static State rest(Vector3dc feet, double yaw, double scale) {
            return posed(feet, yaw, 0.0, 0.0, scale, null);
        }

        public static State posed(Vector3dc feet, double yaw, double headYaw, double pitch, double scale,
                                  @Nullable Limbs limbs) {
            return new State(feet, yaw, yaw + headYaw, pitch, 0.0, 0.0, 0.0, false, false, false, false,
                    HumanoidArm.RIGHT, scale, scale, false, true, limbs, 0.0, 0.0, false, null, PlayerLimbPoses.EMPTY, null,
                    Held.NONE);
        }

        public static State holding(Vector3dc feet, double yaw) {
            return new State(feet, yaw, yaw, 0.0, 0.0, 0.0, 0.0, false, false, true, false, HumanoidArm.RIGHT,
                    PLAYER_MODEL, 1.0, false, true, null, 0.0, 0.0, false, null, PlayerLimbPoses.EMPTY, null, Held.NONE);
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
            boolean vanillaGlide = wearer.isFallFlying() && !SuitDynamics.active(wearer);
            if (vanillaGlide) {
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
            var heldPosture = PlayerPostures.effective(wearer);
            if (heldPosture != null) {
                leanPitch = heldPosture.pitch();
                leanRoll = 0.0;
                lowered = heldPosture.pose() == Pose.SWIMMING;
                if (lowered) pitch = -45.0;
            }
            float freedom = BodyPoses.headFreedom(wearer, partialTick);
            double bodyYaw = Mth.rotLerp(partialTick, wearer.yBodyRotO, wearer.yBodyRot);
            double headYaw = Mth.rotLerp(partialTick, wearer.yHeadRotO, wearer.yHeadRot);
            if (freedom < 1.0F) {
                headYaw = bodyYaw + Mth.wrapDegrees(headYaw - bodyYaw) * freedom;
                if (!vanillaGlide || wearer.getFallFlyingTicks() <= 4) pitch *= freedom;
            }
            boolean unusual = vanillaGlide || wearer.isVisuallySwimming() || wearer.isSleeping()
                    || wearer.isAutoSpinAttack();
            return new State(new Vector3d(feet.x, feet.y, feet.z),
                    bodyYaw, headYaw, pitch, swing, amount, wearer.tickCount + partialTick,
                    (heldPosture != null ? heldPosture.pose() == Pose.CROUCHING : wearer.isCrouching()), wearer.isPassenger() && wearer.getVehicle() != null
                            && wearer.getVehicle().shouldRiderSit(),
                    !wearer.getMainHandItem().isEmpty(), !wearer.getOffhandItem().isEmpty(), wearer.getMainArm(),
                    (wearer instanceof Player ? PLAYER_MODEL : 1.0) * entity, entity, unusual, false, null,
                    leanPitch, leanRoll, lowered, BodyPoses.get(wearer, partialTick), PlayerLimbPoses.get(wearer),
                    HeldBuilds.aiming(wearer), Held.of(wearer, partialTick));
        }
    }

    public record Held(double yaw, double pitch, @Nullable Handle right, @Nullable Handle left, boolean rightGun,
                       boolean leftGun, double attack, @Nullable HumanoidArm attackArm,
                       @Nullable HumanoidArm raised, @Nullable Aiming aiming, double eye) {
        static final Held NONE = new Held(0.0, 0.0, null, null, false, false, 0.0, null, null, null, 0.0);

        static Held of(LivingEntity wearer, float partialTick) {
            Handle main = Handle.of(wearer.getMainHandItem());
            Handle off = Handle.of(wearer.getOffhandItem());
            boolean mainGun = HeldBuilds.gun(wearer, wearer.getMainHandItem());
            boolean offGun = HeldBuilds.gun(wearer, wearer.getOffhandItem());
            if (main == null && off == null && !mainGun && !offGun) return NONE;
            boolean rightHanded = wearer.getMainArm() == HumanoidArm.RIGHT;
            HumanoidArm attackArm = wearer.swingingArm == InteractionHand.OFF_HAND
                    ? wearer.getMainArm().getOpposite() : wearer.getMainArm();
            return new Held(wearer.getViewYRot(partialTick), wearer.getViewXRot(partialTick),
                    rightHanded ? main : off, rightHanded ? off : main, rightHanded ? mainGun : offGun,
                    rightHanded ? offGun : mainGun, wearer.getAttackAnim(partialTick), attackArm,
                    HeldBuilds.raised(wearer), Aiming.of(wearer, partialTick), wearer.getEyeHeight());
        }

        @Nullable Handle handle(HumanoidArm arm) {
            return arm == HumanoidArm.RIGHT ? right : left;
        }

        public boolean gun(HumanoidArm arm) {
            return arm == HumanoidArm.RIGHT ? rightGun : leftGun;
        }

        public boolean armed() {
            return rightGun || leftGun;
        }
    }

    public record Limbs(double rightSwing, double rightRaise, double leftSwing, double leftRaise,
                        double rightLegSwing, double rightLegRaise, double leftLegSwing, double leftLegRaise,
                        double bodySwing, double bodyRaise) {}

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
        remember(wearer);
    }

    public static void remember(LivingEntity wearer) {
        Map<LivingEntity, State[]> posed = wearer.level().isClientSide ? CLIENT_POSED : POSED;
        State[] states = posed.computeIfAbsent(wearer, ignored -> new State[2]);
        states[0] = states[1];
        states[1] = State.of(wearer, 1.0F);
    }

    public static State posed(LivingEntity wearer) {
        State[] states = (wearer.level().isClientSide ? CLIENT_POSED : POSED).get(wearer);
        return states != null && states[1] != null ? states[1] : State.of(wearer, 1.0F);
    }

    public static @Nullable State posedBefore(LivingEntity wearer) {
        State[] states = (wearer.level().isClientSide ? CLIENT_POSED : POSED).get(wearer);
        return states == null ? null : states[0];
    }

    private record PartPose(double x, double y, double z, double xRot, double yRot, double zRot) {}

    private static PartPose part(State state, Bone.Part part, @Nullable HumanoidArm arm) {
        boolean crouch = state.crouching();
        double walk = state.swing() * 0.6662;
        double amount = state.swingAmount();
        PartPose vanilla = switch (part) {
            case HEAD -> new PartPose(0.0, crouch ? 4.2 : 0.0, 0.0, Math.toRadians(state.pitch()),
                    Math.toRadians(Mth.wrapDegrees(state.headYaw() - state.bodyYaw())), 0.0);
            case BODY -> new PartPose(0.0, crouch ? 3.2 : 0.0, 0.0, crouch ? 0.5 : 0.0, 0.0, 0.0);
            case RIGHT_ARM -> arm(state, HumanoidArm.RIGHT, Math.cos(walk + PI) * amount);
            case LEFT_ARM -> arm(state, HumanoidArm.LEFT, Math.cos(walk) * amount);
            case HAND -> {
                HumanoidArm side = arm == null ? state.mainArm() : arm;
                yield swung(state, side,
                        arm(state, side, (side == HumanoidArm.LEFT ? Math.cos(walk) : Math.cos(walk + PI)) * amount));
            }
            case RIGHT_LEG -> leg(state, HumanoidArm.RIGHT, Math.cos(walk) * 1.4 * amount);
            case LEFT_LEG -> leg(state, HumanoidArm.LEFT, Math.cos(walk + PI) * 1.4 * amount);
        };
        boolean right = part == Bone.Part.RIGHT_ARM || part == Bone.Part.RIGHT_LEG
                || (part == Bone.Part.HAND && (arm == null ? state.mainArm() : arm) == HumanoidArm.RIGHT);
        int index = switch (part) {
            case RIGHT_ARM -> PlayerLimbPoses.RIGHT_ARM;
            case LEFT_ARM -> PlayerLimbPoses.LEFT_ARM;
            case RIGHT_LEG -> PlayerLimbPoses.RIGHT_LEG;
            case LEFT_LEG -> PlayerLimbPoses.LEFT_LEG;
            case HAND -> right ? PlayerLimbPoses.RIGHT_ARM : PlayerLimbPoses.LEFT_ARM;
            default -> 0;
        };
        PlayerLimbPoses.Drive drive = state.driven().part(index);
        if (drive == null) return vanilla;
        Vector3d turn = drive.blend(vanilla.xRot(), vanilla.yRot(), vanilla.zRot(), right);
        return new PartPose(vanilla.x(), vanilla.y(), vanilla.z(), turn.x, turn.y, turn.z);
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
        HumanoidArm raised = state.held().raised();
        if (holds && raised == null) xRot = xRot * 0.5 - PI / 10.0;
        double yRot = 0.0;
        if (side == raised) {
            xRot = xRot * 0.5 - 0.9424779 + Math.clamp(Math.toRadians(state.pitch()), -PI * 4.0 / 9.0, 0.43633232);
            yRot = (right ? -PI : PI) / 6.0 + Math.clamp(
                    Math.toRadians(Mth.wrapDegrees(state.headYaw() - state.bodyYaw())), -PI / 6.0, PI / 6.0);
        }
        boolean gun = state.held().gun(side);
        if (state.aiming() != null || gun) {
            xRot = -PI / 2.0 + Math.toRadians(state.pitch());
            Handle handle = state.held().handle(side);
            if (handle != null && handle.aimed()) xRot += GUN_DROOP;
            yRot = Math.toRadians(Mth.wrapDegrees(state.headYaw() - state.bodyYaw())) + (right ? -GUN_TURN : GUN_TURN);
            if (!gun && side != state.aiming()) yRot += right ? -0.4 : 0.4;
        }
        if (state.crouching()) xRot += 0.4;
        boolean steady = state.still() || state.held().armed();
        double bob = steady ? 0.0 : Math.cos(state.age() * 0.09) * 0.05 + 0.05;
        double sway = steady ? 0.0 : Math.sin(state.age() * 0.067) * 0.05;
        zRot += right ? bob : -bob;
        xRot += right ? sway : -sway;
        PartPose pose = new PartPose(right ? -5.0 : 5.0, state.crouching() ? 5.2 : 2.0, 0.0, xRot, yRot, zRot);
        Aiming aiming = state.held().aiming();
        return aiming == null || aiming.arm() != side || state.held().handle(side) == null ? pose
                : sighted(state, side, pose, state.held().handle(side), aiming);
    }

    private static PartPose sighted(State state, HumanoidArm side, PartPose rest, Handle handle, Aiming aiming) {
        Matrix4d model = root(state).invert();
        Quaterniond look = new Quaterniond().rotateY(Math.toRadians(180.0 - state.held().yaw()))
                .rotateX(Math.toRadians(-state.held().pitch()));
        Vector3d above = aiming.sight().at().sub(handle.palm()).mul(handle.scale() * state.modelScale());
        Vector3d line = look.transform(new Vector3d(-above.x, -above.y, 0.0)).add(state.feet())
                .add(0.0, state.held().eye(), 0.0);
        Vector3d ahead = model.transformDirection(look.transform(new Vector3d(0.0, 0.0, -1.0))).normalize();
        Vector3d from = model.transformPosition(line).sub(rest.x() / 16.0, rest.y() / 16.0, rest.z() / 16.0);
        Vector3d hand = toHand(new Matrix4d(), side).transformPosition(handle.hand(side, false).div(16.0));
        double along = from.dot(ahead);
        double reach = along * along - from.lengthSquared() + hand.lengthSquared();
        Vector3d palm = from.fma(-along + Math.sqrt(Math.max(0.0, reach)), ahead).normalize(hand.length());
        double swing = Math.hypot(hand.y, hand.z);
        double turn = -Math.acos(Math.clamp(palm.y / swing, -1.0, 1.0));
        double xRot = turn - Math.atan2(hand.z, hand.y);
        double yRot = Math.atan2(palm.x, palm.z) - Math.atan2(hand.x, swing * Math.sin(turn));
        Quaterniond arm = new Quaterniond().rotateY(yRot).rotateX(xRot);
        Vector3d reached = arm.transform(new Vector3d(hand));
        if (reached.distanceSquared(palm) > 1.0E-12) arm.premul(new Quaterniond().rotateTo(reached, palm));
        Quaterniond blend = new Quaterniond().rotateZ(rest.zRot()).rotateY(rest.yRot()).rotateX(rest.xRot());
        Matrix3d turned = new Matrix3d().rotation(blend.slerp(arm, aiming.amount()));
        return new PartPose(rest.x(), rest.y(), rest.z(), Math.atan2(turned.m12(), turned.m22()),
                Math.asin(Math.clamp(-turned.m02(), -1.0, 1.0)), Math.atan2(turned.m01(), turned.m00()));
    }

    private static PartPose swung(State state, HumanoidArm side, PartPose pose) {
        double attack = state.held().attack();
        Handle handle = state.held().handle(side);
        if (handle == null || handle.aimed() || attack <= 0.0 || side != state.held().attackArm()) return pose;
        boolean right = side == HumanoidArm.RIGHT;
        double body = Math.sin(Math.sqrt(attack) * PI * 2.0) * (right ? 0.2 : -0.2);
        double eased = 1.0 - Math.pow(1.0 - attack, 4.0);
        double chop = Math.sin(eased * PI) * 1.2
                + Math.sin(attack * PI) * -(Math.toRadians(state.pitch()) - 0.7) * 0.75;
        return new PartPose(Math.cos(body) * (right ? -5.0 : 5.0), pose.y(), Math.sin(body) * (right ? 5.0 : -5.0),
                pose.xRot() + (right ? 0.0 : body) - chop, pose.yRot() + body * 3.0,
                pose.zRot() - Math.sin(attack * PI) * 0.4);
    }

    public static Vector3d gunArm(State state, HumanoidArm side) {
        PartPose pose = arm(state, side, 0.0);
        return new Vector3d(pose.xRot(), pose.yRot(), pose.zRot());
    }

    public static Matrix4d gunArmInView(HumanoidArm side) {
        double out = side == HumanoidArm.RIGHT ? -1.0 : 1.0;
        Vector3d shoulder = new Vector3d(out * 5.0, 2.0, 0.0).div(16.0);
        return new Matrix4d().translation(0.0, -EYE_HEIGHT, 0.0).mul(root(State.holding(new Vector3d(), 180.0)))
                .translate(shoulder).rotateZYX(0.0, out * GUN_TURN, -PI / 2.0 + GUN_DROOP).translate(shoulder.negate());
    }

    public static Quaterniond aim(State state, @Nullable HumanoidArm arm) {
        HumanoidArm side = arm == null ? state.mainArm() : arm;
        if (!state.held().gun(side) || state.limbs() != null) return new Quaterniond();
        Quaterniond hand = bone(state, Bone.Part.HAND, side, arm(state, side, 0.0))
                .getUnnormalizedRotation(new Quaterniond()).normalize();
        return hand.conjugate().mul(new Quaterniond().rotateY(Math.toRadians(180.0 - state.held().yaw()))
                .rotateX(Math.toRadians(-state.held().pitch())));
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
        return bone(state, part, arm, part(state, part, arm));
    }

    private static Matrix4d bone(State state, Bone.Part part, @Nullable HumanoidArm arm, PartPose pose) {
        Matrix4d matrix = root(state)
                .translate(pose.x() / 16.0, pose.y() / 16.0, pose.z() / 16.0)
                .rotateZYX(pose.zRot(), pose.yRot(), pose.xRot());
        return part == Bone.Part.HAND ? toHand(matrix, arm == null ? state.mainArm() : arm) : matrix;
    }

    private static Matrix4d toHand(Matrix4d arm, HumanoidArm side) {
        return arm.rotateX(Math.toRadians(-90.0)).rotateY(Math.toRadians(180.0))
                .translate((side == HumanoidArm.LEFT ? -1.0 : 1.0) / 16.0, 0.125, -0.625);
    }

    public static Matrix4d root(State state) {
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
                .translate(0.0, -MODEL_LIFT, 0.0);
        Limbs limbs = state.limbs();
        if (limbs != null) {
            Vector3d tilt = limbRotation(limbs.bodySwing(), limbs.bodyRaise(), true);
            matrix.rotateZYX(tilt.z, tilt.y, tilt.x);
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

    public static Pose3d held(State state, Handle handle, Bone bone, @Nullable HumanoidArm arm,
                              Vector3dc rotationPoint) {
        Pose3d pose = frame(state, Bone.HAND, arm, rotationPoint, handle.scale());
        HumanoidArm side = arm == null ? state.mainArm() : arm;
        boolean raised = side == state.held().raised();
        pose.orientation().mul(aim(state, arm)).mul(handle.turn(side, raised));
        bone(state, Bone.Part.HAND, arm).transformPosition(
                handle.hand(side, raised).div(16.0), pose.position());
        pose.position().add(pose.orientation().transform(handle.mount(bone).sub(handle.palm()).mul(pose.scale().x())));
        pose.orientation().mul(bone.facing().turn());
        pose.scale().mul(handle.size(bone));
        return pose;
    }

    public static void forget(LivingEntity wearer) {
        SWINGS.remove(wearer);
    }

    private WearerRig() {}
}
