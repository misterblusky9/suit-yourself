package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import com.misterblusky9.suityourself.build.PlayerPostures;
import com.misterblusky9.suityourself.build.SuitDynamics;
import com.misterblusky9.suityourself.build.SuitFlightState;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.build.PostureStabilizer;
import org.joml.Quaterniond;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.suityourself.network.HardPointPushPayload;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import java.util.ArrayList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;
import java.util.List;
import java.util.UUID;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class MergedDynamicsTests {
    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void gyroBudget(GameTestHelper helper) {
        helper.assertTrue(SuitDynamics.gyro(1, 0) == 1, "bare body should have full gyro");
        helper.assertTrue(SuitDynamics.gyro(1, .5) == .5, "half torso lock should halve gyro");
        helper.assertTrue(SuitDynamics.gyro(.5, 0) == .5, "mass should reduce gyro");
        helper.assertTrue(SuitDynamics.gyro(.2, 0) == .2 && SuitDynamics.gyro(1, 1) == 0, "heavy gyro should taper; fully claimed natural gyro should be zero");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void ordinaryArmorAndFallingAero(GameTestHelper helper) {
        ItemStack chest = new ItemStack(Items.IRON_CHESTPLATE);
        ItemStack mount = new ItemStack(ModItems.HARD_POINT.get());
        BuildHostBlockEntity.retoken(mount, UUID.randomUUID());
        helper.assertTrue(Pieces.mount(chest, Bone.CHEST_BACK_CENTRE_2, mount), "failed to mount hard point");
        var player = FlightRig.wearer(helper, chest, "merged_dynamics");
        helper.assertTrue(SuitDynamics.active(player), "ordinary hardpoint armor should activate dynamics");
        var tensor = SuitDynamics.bodyInertia(player, 1);
        helper.assertTrue(tensor.isFinite() && tensor.determinant() > 0, "body inertia must be invertible");
        var aero = new HardPointPushPayload.Aero(new double[]{1,0,0,0,1,0,0,0,1}, new Vector3d());
        var packet = new HardPointPushPayload(new Vector3d(), List.of(), aero, 0, HardPointPushPayload.Spin.none());
        var velocity = new Vector3d(0, -.5, 0);
        helper.assertTrue(packet.apply(velocity, false, true, null).y > -.5, "falling aero was not applied");
        helper.assertTrue(packet.applyForces(velocity, false, null).y == -.5, "disabled aero must remain disabled");
        player.setOnGround(true);
        helper.assertTrue(SuitDynamics.aeroActive(player), "grounded wings must have aero for a rolling takeoff");
        helper.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void continuousForces(GameTestHelper helper) {
        var thrust = new HardPointPushPayload.Thrust(new Vector3d(0,0,.1), new Vector3d(0,0,-1), 20, new Vector3d(1,0,0));
        var aero = new HardPointPushPayload.Aero(new double[]{.2,0,0,0,.2,0,0,0,.2}, new Vector3d());
        var packet = new HardPointPushPayload(new Vector3d(), List.of(thrust), aero, .005, HardPointPushPayload.Spin.none());
        for (double speed : new double[]{0,.5,1,1.5,1.9,2,3}) {
            var v = new Vector3d(0,-.1,speed);
            double[] a = new double[1], b = new double[1];
            var falling = packet.apply(v, false, true, a);
            var gliding = packet.apply(v, true, true, b);
            helper.assertTrue(falling.distance(gliding) < 1e-12 && a[0] == b[0], "glide flag changed thrust or aero");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void continuousSupportAndAuthority(GameTestHelper helper) {
        double support = 1;
        for (int i = 0; i < 4; i++) {
            double next = SuitDynamics.support(support, false);
            helper.assertTrue(Math.abs(next - support) <= .25 && next < support, "takeoff support discontinuity");
            support = next;
        }
        helper.assertTrue(support == 0 && SuitDynamics.locomotion(support, 0) == 0, "zero authority must have no air input");
        for (int i = 0; i < 4; i++) support = SuitDynamics.support(support, true);
        helper.assertTrue(support == 1 && SuitDynamics.locomotion(support, 0) == 1, "contact must restore ordinary ground input");
        var parts = new PlayerLimbPoses.Drive[PlayerLimbPoses.COUNT];
        parts[PlayerLimbPoses.LEFT_LEG] = new PlayerLimbPoses.Drive(0,0,1);
        helper.assertTrue(Math.abs(SuitDynamics.gyro(1, new PlayerLimbPoses.Snapshot(parts,null)) - .91) < 1e-9, "leg balance budget");
        parts[PlayerLimbPoses.TORSO] = new PlayerLimbPoses.Drive(0,0,1);
        helper.assertTrue(SuitDynamics.gyro(1, new PlayerLimbPoses.Snapshot(parts,null)) == 0, "fully claimed torso must remove natural gyro");
        helper.assertTrue(Math.abs(SuitDynamics.gyroBudget(1, new PlayerLimbPoses.Snapshot(parts,null)).driven() - .91) < 1e-9,
                "explicit torso must share the same limb-limited budget");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void continuousTravel(GameTestHelper helper) {
        var chest = new ItemStack(Items.IRON_CHESTPLATE);
        var mount = new ItemStack(ModItems.HARD_POINT.get());
        BuildHostBlockEntity.retoken(mount, UUID.randomUUID());
        helper.assertTrue(Pieces.mount(chest, Bone.CHEST_BACK_CENTRE_2, mount), "mount failed");
        var player = FlightRig.wearer(helper, chest, "continuous_travel");
        var start = player.position();
        var motion = new net.minecraft.world.phys.Vec3(.7,-.2,.3);
        player.setOnGround(false);
        player.setDeltaMovement(motion);
        player.travel(net.minecraft.world.phys.Vec3.ZERO);
        var falling = player.getDeltaMovement();
        player.setPos(start.x,start.y,start.z);
        player.setOnGround(false);
        player.setDeltaMovement(motion);
        player.startFallFlying();
        helper.assertTrue(player.isFallFlying(), "glide flag not set");
        player.travel(net.minecraft.world.phys.Vec3.ZERO);
        helper.assertTrue(falling.distanceTo(player.getDeltaMovement()) < 1e-6, "vanilla glide still changes travel velocity");
        helper.assertTrue(PlayerPostures.eligible(player), "glide must not invalidate posture authority");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void airInputSteersButNeverAccelerates(GameTestHelper helper) {
        var chest = new ItemStack(Items.IRON_CHESTPLATE);
        var mount = new ItemStack(ModItems.HARD_POINT.get());
        BuildHostBlockEntity.retoken(mount, UUID.randomUUID());
        helper.assertTrue(Pieces.mount(chest, Bone.CHEST_BACK_CENTRE_2, mount), "mount failed");
        var player = FlightRig.wearer(helper, chest, "air_input");
        var high = player.position().add(0, 40, 0);
        var forward = new net.minecraft.world.phys.Vec3(0, 0, .98);
        player.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
        for (int i = 0; i < 100; i++) {
            player.setPos(high.x, high.y, high.z);
            player.setOnGround(false);
            player.travel(forward);
        }
        double held = player.getDeltaMovement().horizontalDistance();
        helper.assertTrue(held > .1 && held < .23, "air input acted as an engine: " + held);
        player.setPos(high.x, high.y, high.z);
        player.setOnGround(false);
        player.setDeltaMovement(1, 0, 0);
        player.travel(net.minecraft.world.phys.Vec3.ZERO);
        double kept = player.getDeltaMovement().horizontalDistance();
        helper.assertTrue(Math.abs(kept - .99) < 1e-3, "long airtime lost flight momentum: " + kept);
        player.setPos(high.x, high.y, high.z);
        player.setOnGround(true);
        player.travel(net.minecraft.world.phys.Vec3.ZERO);
        player.setPos(high.x, high.y, high.z);
        player.setOnGround(false);
        player.setDeltaMovement(1, 0, 0);
        player.travel(net.minecraft.world.phys.Vec3.ZERO);
        double jump = player.getDeltaMovement().horizontalDistance();
        helper.assertTrue(Math.abs(jump - .91) < 1e-3, "an ordinary jump no longer moves like vanilla: " + jump);
        helper.succeed();
    }

    private static ItemStack mountedChest(GameTestHelper helper) {
        var chest = new ItemStack(Items.IRON_CHESTPLATE);
        var mount = new ItemStack(ModItems.HARD_POINT.get());
        BuildHostBlockEntity.retoken(mount, UUID.randomUUID());
        helper.assertTrue(Pieces.mount(chest, Bone.CHEST_BACK_CENTRE_2, mount), "mount failed");
        return chest;
    }

    private static void platform(GameTestHelper helper, Vec3 centre, BlockState state) {
        var origin = BlockPos.containing(centre).below();
        for (var pos : BlockPos.betweenClosed(origin.offset(-6, 0, -6), origin.offset(6, 0, 12)))
            helper.getLevel().setBlock(pos, state, 2);
    }

    private static List<Vec3> jump(ServerPlayer player, Vec3 floor, boolean sprinting) {
        player.stopFallFlying();
        player.setPos(floor.x, floor.y + .5, floor.z);
        player.setDeltaMovement(Vec3.ZERO);
        player.setOnGround(false);
        for (int i = 0; i < 20; i++) player.travel(Vec3.ZERO);
        player.setSprinting(sprinting);
        player.jumpFromGround();
        var path = new ArrayList<Vec3>();
        for (int i = 0; i < 30; i++) {
            player.travel(new Vec3(0, 0, .98));
            path.add(player.position());
        }
        return path;
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics_landing")
    public static void ordinaryJumpsAndLandingsMatchVanilla(GameTestHelper helper) {
        var suited = FlightRig.wearer(helper, mountedChest(helper), "suited_jump");
        var plain = FlightRig.wearer(helper, new ItemStack(Items.IRON_CHESTPLATE), "plain_jump");
        var floor = suited.position().add(0, -30, 0);
        platform(helper, floor, Blocks.STONE.defaultBlockState());
        for (boolean sprinting : new boolean[]{false, true}) {
            var expected = jump(plain, floor, sprinting);
            var actual = jump(suited, floor, sprinting);
            for (int i = 0; i < expected.size(); i++)
                helper.assertTrue(expected.get(i).distanceTo(actual.get(i)) < 1e-6,
                        "jump differs from vanilla at tick " + i + ", sprinting=" + sprinting);
            helper.assertTrue(suited.onGround(), "never landed");
        }
        platform(helper, floor, Blocks.AIR.defaultBlockState());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics_takeoff")
    public static void mechanicalTakeoffStaysUpright(GameTestHelper helper) {
        var player = FlightRig.wearer(helper, mountedChest(helper), "takeoff");
        var floor = player.position().add(0, -30, 0);
        platform(helper, floor, Blocks.STONE.defaultBlockState());
        var thrust = new HardPointPushPayload(new Vector3d(0, .12, 0), List.of(),
                HardPointPushPayload.Aero.none(), 0, HardPointPushPayload.Spin.none());
        player.setPos(floor.x, floor.y, floor.z);
        player.setOnGround(true);
        for (int i = 0; i < 40; i++) {
            var v = player.getDeltaMovement();
            var pushed = thrust.applyForces(new Vector3d(v.x, v.y, v.z), true, null);
            player.setDeltaMovement(pushed.x, pushed.y, pushed.z);
            player.travel(Vec3.ZERO);
            helper.assertTrue(Math.abs(PostureStabilizer.mobilityTarget(new Quaterniond(), 0, false, 0, -70).orientation().w) > .999,
                    "powered climb must not request prone without flight intent");
        }
        helper.assertTrue(player.getY() > floor.y + 3, "thrust did not take off: " + (player.getY() - floor.y));
        platform(helper, floor, Blocks.AIR.defaultBlockState());
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void flightIntentAndRecovery(GameTestHelper helper) {
        var upright = new Quaterniond();
        var prone = new Quaterniond().rotateX(Math.PI / 2);
        helper.assertTrue(Math.abs(PostureStabilizer.mobilityTarget(upright, 0, false, 0, 80).orientation().dot(upright)) > .999,
                "ordinary airborne posture must stay upright");
        helper.assertTrue(Math.abs(PostureStabilizer.mobilityTarget(upright, 0, true, 0, 0).orientation().dot(prone)) > .999,
                "deliberate glide activation must request prone");
        helper.assertTrue(Math.abs(PostureStabilizer.mobilityTarget(prone, 0, false, 0, 0).orientation().dot(upright)) > .999,
                "deliberate exit must request upright independently of gaze");
        helper.assertTrue(Math.abs(PostureStabilizer.mobilityTarget(prone, 0, true, 0, 0).orientation().dot(prone)) > .999,
                "dedicated flight keeps the prone target");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void heavySuitsSteerThroughOrdinaryJumps(GameTestHelper helper) {
        double steadiness = 1;
        for (int tick = 1; tick <= SuitDynamics.JUMP_TICKS; tick++) {
            steadiness = SuitDynamics.steadiness(steadiness, tick);
            helper.assertTrue(SuitDynamics.locomotion(steadiness, 0) == 1, "lost steering during a jump at tick " + tick);
        }
        for (int tick = SuitDynamics.JUMP_TICKS + 1; tick <= SuitDynamics.JUMP_TICKS + 4; tick++) {
            double next = SuitDynamics.steadiness(steadiness, tick);
            helper.assertTrue(next < steadiness && steadiness - next <= .25, "steering did not fade out smoothly");
            steadiness = next;
        }
        helper.assertTrue(SuitDynamics.locomotion(steadiness, 0) == 0, "long airtime kept unearned steering");
        helper.succeed();
    }

    private static List<Vec3> flight(ServerPlayer player, Vec3 start, boolean toggling) {
        var thrust = new HardPointPushPayload(new Vector3d(), List.of(new HardPointPushPayload.Thrust(
                new Vector3d(0, .05, .1), new Vector3d(0, 0, -1), 20, new Vector3d())),
                HardPointPushPayload.Aero.none(), 0, HardPointPushPayload.Spin.none());
        player.stopFallFlying();
        player.setOnGround(true);
        player.travel(Vec3.ZERO);
        player.setPos(start.x, start.y, start.z);
        player.setDeltaMovement(0, 0, .8);
        var path = new ArrayList<Vec3>();
        for (int i = 0; i < 60; i++) {
            if (toggling && i % 7 == 0) {
                if (player.isFallFlying()) player.stopFallFlying();
                else player.startFallFlying();
            }
            player.setOnGround(false);
            var v = player.getDeltaMovement();
            var pushed = thrust.applyForces(new Vector3d(v.x, v.y, v.z), true, null);
            player.setDeltaMovement(pushed.x, pushed.y, pushed.z);
            player.travel(new Vec3(.98, 0, .98));
            path.add(player.getDeltaMovement());
        }
        return path;
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void glideTransitionsAddNoMomentum(GameTestHelper helper) {
        var player = FlightRig.wearer(helper, mountedChest(helper), "transitions");
        var start = player.position().add(0, 40, 0);
        var steady = flight(player, start, false);
        var toggled = flight(player, start, true);
        for (int i = 0; i < steady.size(); i++)
            helper.assertTrue(steady.get(i).distanceTo(toggled.get(i)) < 1e-6, "glide toggle changed velocity at tick " + i);
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void glideKeepsFallAndWallSafety(GameTestHelper helper) {
        float[] taken = {0};
        var player = new FakePlayer(helper.getLevel(), new GameProfile(UUID.randomUUID(), "safety")) {
            @Override
            public boolean hurt(DamageSource source, float amount) {
                if (source.is(DamageTypes.FLY_INTO_WALL)) taken[0] += amount;
                return true;
            }
        };
        player.setItemSlot(EquipmentSlot.CHEST, mountedChest(helper));
        var start = helper.absoluteVec(new Vec3(4.5, 0, 4.5)).add(0, 60, 0);
        player.setPos(start.x, start.y, start.z);
        player.startFallFlying();
        player.setDeltaMovement(0, -.1, 0);
        player.fallDistance = 10;
        player.travel(Vec3.ZERO);
        helper.assertTrue(player.fallDistance <= 1.5F, "slow glide kept fall distance " + player.fallDistance);
        var wall = BlockPos.containing(start).south();
        for (var pos : BlockPos.betweenClosed(wall.offset(-1, -2, 0), wall.offset(1, 3, 0)))
            helper.getLevel().setBlock(pos, Blocks.STONE.defaultBlockState(), 2);
        player.setPos(start.x, start.y, start.z);
        player.setDeltaMovement(0, 0, 1);
        player.travel(Vec3.ZERO);
        for (var pos : BlockPos.betweenClosed(wall.offset(-1, -2, 0), wall.offset(1, 3, 0)))
            helper.getLevel().setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
        helper.assertTrue(taken[0] > 0, "flying into a wall did no damage");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void hardPointChestCanEnterGlide(GameTestHelper helper) {
        for (var item : List.of(Items.IRON_CHESTPLATE,
                net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("create", "netherite_backtank")))) {
            helper.assertTrue(item != Items.AIR, "missing Create netherite backtank");
            ItemStack chest = new ItemStack(item);
            var player = FlightRig.wearer(helper, chest, "hardpoint_glide");
            helper.assertTrue(!chest.canElytraFly(player), "plain chest equipment should not glide");
            ItemStack mount = new ItemStack(ModItems.HARD_POINT.get());
            BuildHostBlockEntity.retoken(mount, UUID.randomUUID());
            helper.assertTrue(Pieces.mount(chest, Bone.CHEST_BACK_CENTRE_2, mount), "mount failed");
            helper.assertTrue(chest.canElytraFly(player), "built chest should grant glide");
            player.setOnGround(false);
            player.setDeltaMovement(0, -0.2, 0);
            helper.assertTrue(player.tryToStartFallFlying(), "vanilla glide initiation failed");
            helper.assertTrue(player.isFallFlying(), "glide flag not set");
            helper.assertTrue(chest.elytraFlightTick(player, 1), "built chest did not sustain glide");
            player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
            helper.assertTrue(!chest.canElytraFly(player), "unequipped built chest should not grant glide");
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "merged_dynamics")
    public static void flightIntentSurvivesManeuvers(GameTestHelper helper) {
        var player = FlightRig.wearer(helper, mountedChest(helper), "flight_intent");
        var start = player.position();
        player.setOnGround(false);
        SuitFlightState.tick(player);
        helper.assertTrue(!SuitFlightState.flight(player), "airborne alone must not arm flight");
        SuitFlightState.requestFlight(player);
        helper.assertTrue(SuitFlightState.flight(player), "flight request was ignored");
        for (int i = 1; i < 8; i++) {
            player.setPos(start.x, start.y + i, start.z);
            player.setOnGround(false);
            SuitFlightState.tick(player);
            helper.assertTrue(SuitFlightState.flight(player), "ascent without vanilla glide lost flight intent");
        }
        SuitFlightState.toggle(player);
        helper.assertTrue(!SuitFlightState.flight(player), "second deliberate press must exit in midair");
        SuitFlightState.toggle(player);
        helper.assertTrue(SuitFlightState.flight(player), "flight should be re-enterable");
        player.setOnGround(true);
        BodyPoses.set(player, new Quaterniond().rotateX(Math.PI / 2));
        for (int i = 0; i < 4; i++) SuitFlightState.tick(player);
        helper.assertTrue(!SuitFlightState.flight(player), "sustained sideways contact must exit dedicated flight");
        helper.assertTrue(!SuitFlightState.grounded(player), "sideways contact is not standing");
        BodyPoses.set(player, new Quaterniond());
        for (int i = 0; i < 3; i++) SuitFlightState.tick(player);
        helper.assertTrue(!SuitFlightState.flight(player), "upright landing did not clear flight intent");
        helper.assertTrue(SuitFlightState.grounded(player), "stable upright contact not recognized");
        SuitFlightState.input(player, true);
        player.setPos(start.x + .1, start.y + 7, start.z);
        SuitFlightState.tick(player);
        helper.assertTrue(SuitFlightState.walking(player), "voluntary supported movement not recognized");
        SuitFlightState.input(player, false);
        player.setPos(start.x + .2, start.y + 7, start.z);
        SuitFlightState.tick(player);
        helper.assertTrue(!SuitFlightState.walking(player), "mechanical displacement misclassified as walking");
        helper.succeed();
    }
}
