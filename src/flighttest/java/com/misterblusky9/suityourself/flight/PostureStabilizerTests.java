package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.build.PostureStabilizer;
import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.build.SuitDynamics;
import org.joml.Matrix3d;
import org.joml.Vector3d;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class PostureStabilizerTests {
    private static Quaterniond pitch(double yaw, double degrees) {
        return new Quaterniond().rotationY(yaw).rotateX(Math.toRadians(degrees));
    }

    private static boolean same(Quaterniond a, Quaterniond b) {
        return Math.abs(a.dot(b)) > 1 - 1e-9;
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "posture_stabilizer")
    public static void reversibleFlightTargets(GameTestHelper helper) {
        for (double yaw : new double[]{0, .8, -2.7}) {
            for (double angle : new double[]{0, 44, 90, 140}) {
                var q = pitch(yaw, angle);
                helper.assertTrue(same(PostureStabilizer.mobilityTarget(q, 0, false, 0, -80).orientation(), pitch(yaw, 0)),
                        "ordinary balance must recover upright regardless of gaze or inclination");
                helper.assertTrue(same(PostureStabilizer.mobilityTarget(q, 0, true, 0, 0).orientation(), pitch(0, 90)),
                        "flight must request prone without rotating the body directly");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "posture_stabilizer")
    public static void contactAndComposure(GameTestHelper helper) {
        var prone = pitch(.7, 90);
        helper.assertTrue(same(PostureStabilizer.mobilityTarget(prone, 1, true, 0, 0).orientation(), pitch(.7, 0)),
                "ground recovery must prefer upright");
        helper.assertTrue(PostureStabilizer.composure(.1) == 1 && PostureStabilizer.composure(.35) < 1
                && PostureStabilizer.composure(.6) < .21, "fast rotation should weaken correction");
        helper.succeed();
    }
    private static PlayerLimbPoses.Snapshot torso(float swing, float authority, PlayerLimbPoses.TorsoFrame frame) {
        var parts = new PlayerLimbPoses.Drive[PlayerLimbPoses.COUNT];
        parts[PlayerLimbPoses.TORSO] = new PlayerLimbPoses.Drive(swing, 0, authority, frame);
        return new PlayerLimbPoses.Snapshot(parts, null);
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "posture_stabilizer")
    public static void recordedReferenceFrames(GameTestHelper helper) {
        var gravity = PlayerLimbPoses.TorsoFrame.GRAVITY;
        var look = PlayerLimbPoses.TorsoFrame.LOOK_VECTOR;
        for (double yaw : new double[]{0, .8, -2.7}) {
            var current = pitch(yaw, 90);
            var upright = torso(0, 1, gravity).part(PlayerLimbPoses.TORSO);
            var prone = torso(90, 1, gravity).part(PlayerLimbPoses.TORSO);
            helper.assertTrue(same(PostureStabilizer.recordedTarget(current, upright, 12, 70), pitch(yaw, 0)),
                    "upright recording must request feet down from prone, independent of gaze");
            helper.assertTrue(same(PostureStabilizer.recordedTarget(pitch(yaw, 0), prone, 120, -80), pitch(yaw, 90)),
                    "horizontal recording must request prone from upright");
            var half = torso(90, .5F, gravity).part(PlayerLimbPoses.TORSO);
            helper.assertTrue(same(PostureStabilizer.recordedTarget(pitch(yaw, 0), half, 0, 0), pitch(yaw, 90)),
                    "analog input changes authority, not the recorded target");
        }
        var neutralLook = torso(0, 1, look).part(PlayerLimbPoses.TORSO);
        helper.assertTrue(same(PostureStabilizer.recordedTarget(new Quaterniond(), neutralLook, 0, 0), pitch(0, 90)),
                "neutral look-vector recording should reproduce old horizontal flight target");
        helper.assertTrue(same(PostureStabilizer.recordedTarget(new Quaterniond(), neutralLook, 0, -90), pitch(0, 0)),
                "look-vector mode must follow vertical gaze");
        helper.assertTrue(PlayerLimbPoses.TorsoFrame.load("") == gravity, "old driver NBT should default to gravity");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "posture_stabilizer")
    public static void sharedTorsoImpulse(GameTestHelper helper) {
        var gravity = PlayerLimbPoses.TorsoFrame.GRAVITY;
        var disabled = PlayerLimbPoses.TorsoFrame.DISABLED;
        var current = pitch(0, 90);
        var natural = PostureStabilizer.mobilityTarget(current, 0, true, 0, 0);
        var inertia = new Matrix3d().identity();
        var still = new Vector3d();
        var upright = pitch(0, 0);
        for (float signal : new float[]{0, 1f/3, .5f, 2f/3, 1}) {
            var budget = SuitDynamics.gyroBudget(1, torso(0, signal, gravity));
            helper.assertTrue(Math.abs(budget.natural() + budget.driven() - 1) < 1e-9,
                    "redstone must blend natural and driven torque capacities");
            var impulse = PostureStabilizer.sharedImpulse(current, natural, upright, inertia, still, PostureStabilizer.RATE, PostureStabilizer.BARE_IMPULSE, budget);
            helper.assertTrue(Math.abs(impulse.x + .1 * signal) < 1e-7 && impulse.length() <= .10000001,
                    "recorded upright must take its proportional share of corrective impulse");
        }
        var full = SuitDynamics.gyroBudget(1, torso(0, 1, gravity));
        var off = SuitDynamics.gyroBudget(1, torso(0, 1, disabled));
        var heavy = SuitDynamics.gyroBudget(.2, torso(0, 1, gravity));
        helper.assertTrue(PostureStabilizer.sharedImpulse(current, natural, upright, inertia, still, PostureStabilizer.RATE, PostureStabilizer.BARE_IMPULSE, full).x < 0,
                "full power must recover across the passive well boundary");
        helper.assertTrue(PostureStabilizer.sharedImpulse(current, natural, upright, inertia, new Vector3d(.2,0,0), PostureStabilizer.RATE, PostureStabilizer.BARE_IMPULSE, off).lengthSquared() == 0,
                "free mode must exert no active impulse");
        helper.assertTrue(PostureStabilizer.sharedImpulse(current, natural, upright, inertia, still, PostureStabilizer.RATE, PostureStabilizer.BARE_IMPULSE, heavy).x < 0,
                "driven servo must retain finite authority under heavy load");
        var half = SuitDynamics.gyroBudget(1, torso(0, .5F, gravity));
        var spin = new Vector3d(.01,0,0);
        var damping = PostureStabilizer.sharedImpulse(current, natural, current, inertia, spin, PostureStabilizer.RATE, PostureStabilizer.BARE_IMPULSE, half);
        helper.assertTrue(damping.distance(new Vector3d(-.01,0,0)) < 1e-9, "shared damping must not double");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "posture_stabilizer")
    public static void presetLandingAndRamp(GameTestHelper helper) {
        var current = pitch(.7, 135);
        var up = torso(70, 1, PlayerLimbPoses.TorsoFrame.UPRIGHT).part(PlayerLimbPoses.TORSO);
        var flat = torso(35, 1, PlayerLimbPoses.TorsoFrame.HORIZONTAL).part(PlayerLimbPoses.TORSO);
        var damp = torso(0, 1, PlayerLimbPoses.TorsoFrame.DAMPENED).part(PlayerLimbPoses.TORSO);
        helper.assertTrue(same(PostureStabilizer.recordedTarget(current, up, 120, -70), pitch(.7, 0)), "upright preset depends on recording or view");
        helper.assertTrue(same(PostureStabilizer.recordedTarget(current, flat, 0, -85), pitch(0,90)), "horizontal preset depends on pitch");
        helper.assertTrue(same(PostureStabilizer.recordedTarget(current, damp, 0, 0), current), "dampened must not select a pose");
        helper.assertTrue(SuitDynamics.landingReady(true, 1, pitch(.7, 4), .03, up, false), "powered upright must allow walking recovery");
        helper.assertTrue(!SuitDynamics.landingReady(true, 1, pitch(.7, 90), 0, up, false), "sideways collision must not count as feet-down landing");
        helper.assertTrue(!SuitDynamics.landingReady(true, 1, pitch(.7, 0), .2, up, false), "fast rotation must not be snapped upright");
        helper.assertTrue(!SuitDynamics.landingReady(true, 1, pitch(.7, 0), 0, flat, false), "horizontal preset must retain control");
        float a = 0;
        for (int i = 1; i <= 8; i++) {
            a = SuitDynamics.ramp(a, 1, 8);
            helper.assertTrue(Math.abs(a - i/8f) < 1e-6, "binary input must ramp over time");
        }
        for (int i = 7; i >= 0; i--) {
            a = SuitDynamics.ramp(a, 0, 8);
            helper.assertTrue(Math.abs(a - i/8f) < 1e-6, "release must also ramp");
        }
        var blend = PlayerLimbPoses.blendClaims(java.util.List.of(new PlayerLimbPoses.Drive(-30, 0, .5f),
                new PlayerLimbPoses.Drive(50, 0, .5f)));
        helper.assertTrue(blend != null && blend.swing() == 10 && blend.authority() == 1, "crossfade must blend recorded poses");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "posture_stabilizer")
    public static void drivenRecoveryWithLockedLimbs(GameTestHelper helper) {
        var parts = new PlayerLimbPoses.Drive[PlayerLimbPoses.COUNT];
        for (int i = 1; i < parts.length; i++) parts[i] = new PlayerLimbPoses.Drive(0,0,1);
        parts[PlayerLimbPoses.TORSO] = new PlayerLimbPoses.Drive(0,0,1,PlayerLimbPoses.TorsoFrame.UPRIGHT);
        var budget = SuitDynamics.gyroBudget(.5, new PlayerLimbPoses.Snapshot(parts,null));
        helper.assertTrue(Math.abs(budget.driven() - .38) < 1e-8 && budget.natural() == 0, "driven gyro must share the mass and limb budget");
        var inertia = new Matrix3d().scaling(1.2, .8, 1.5);
        var current = pitch(0, 140);
        var omega = new Vector3d(.2,0,0);
        for (int t = 0; t < 160; t++) {
            omega.div(1 + PostureStabilizer.PASSIVE_SPIN_DRAG);
            var natural = PostureStabilizer.mobilityTarget(current, 0, false, 0, 50);
            var target = PostureStabilizer.recordedTarget(current, parts[PlayerLimbPoses.TORSO], 0, 50);
            var impulse = PostureStabilizer.sharedImpulse(current, natural, target, inertia, omega, PostureStabilizer.RATE, PostureStabilizer.BARE_IMPULSE, budget);
            helper.assertTrue(impulse.length() <= .1 * budget.driven() + 1e-8, "servo exceeded its physical cap");
            omega.add(new Matrix3d(inertia).invert().transform(impulse));
            double angle = omega.length();
            if (angle > 1e-10) current.premul(new Quaterniond().fromAxisAngleRad(omega.x/angle,omega.y/angle,omega.z/angle,angle)).normalize();
        }
        helper.assertTrue(SuitDynamics.upright(current, 2) && omega.length() < .01, "driven gyro failed to recover from a rotating dive");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40, batch = "posture_stabilizer")
    public static void unevenJetsCanOverpowerThenRecover(GameTestHelper helper) {
        var parts = new PlayerLimbPoses.Drive[PlayerLimbPoses.COUNT];
        for (int i = 1; i < parts.length; i++) parts[i] = new PlayerLimbPoses.Drive(0, 0, 1);
        parts[PlayerLimbPoses.TORSO] = new PlayerLimbPoses.Drive(0, 0, 1, PlayerLimbPoses.TorsoFrame.UPRIGHT);
        var budget = SuitDynamics.gyroBudget(.5, new PlayerLimbPoses.Snapshot(parts, null));
        var inertia = new Matrix3d().scaling(1.2, .8, 1.5);
        for (double external : new double[]{.012, .12}) {
            var q = new Quaterniond();
            var omega = new Vector3d();
            double peak = 0;
            for (int tick = 0; tick < 220; tick++) {
                if (tick < 140) omega.x += external / 1.2;
                omega.div(1 + PostureStabilizer.PASSIVE_SPIN_DRAG);
                var natural = PostureStabilizer.mobilityTarget(q, 0, false, 0, 0);
                var target = PostureStabilizer.recordedTarget(q, parts[PlayerLimbPoses.TORSO], 0, 0);
                var impulse = PostureStabilizer.sharedImpulse(q, natural, target, inertia, omega,
                        PostureStabilizer.RATE, PostureStabilizer.BARE_IMPULSE, budget);
                omega.add(new Matrix3d(inertia).invert().transform(impulse));
                double speed = omega.length();
                peak = Math.max(peak, speed);
                if (speed > 1e-10) q.premul(new Quaterniond().fromAxisAngleRad(omega.x/speed, omega.y/speed, omega.z/speed, speed)).normalize();
            }
            helper.assertTrue(external < .02 ? peak < .02 : peak > .55,
                    "small disturbance should balance; large imbalance must cause loss of control");
            helper.assertTrue(SuitDynamics.upright(q, 2) && omega.length() < .01,
                    "reducing the imbalance must allow recovery without a pose snap");
        }
        helper.succeed();
    }
}
