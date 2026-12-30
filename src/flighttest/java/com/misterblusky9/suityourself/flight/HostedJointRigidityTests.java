package com.misterblusky9.suityourself.flight;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.item.ModItems;
import com.misterblusky9.suityourself.network.HardPointPushPayload;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.index.SimBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class HostedJointRigidityTests {
    private static final Bone SPOT = Bone.CHEST_BACK_CENTRE_2;
    private static final Direction OUT = Direction.SOUTH;
    private static final Direction SIDE = Direction.EAST;
    private static final Vector3d GLIDE = new Vector3d(0.4, -0.8, 1.2);
    private static final Vector3d STILL = new Vector3d();
    private static final Vector3d LEVEL = new Vector3d(0.4, 0.0, 1.5);
    private static final int ASSEMBLE_AT = 20;
    private static final int SETTLE = 10;
    private static final int END = 100;
    private static final double MAX_GAP = 0.02;
    private static final double MAX_AXIS = Math.toRadians(0.5);
    private static final double MAX_ANCHOR = 1.0E-3;
    private static final double MAX_ANCHOR_TURN = 1.0E-3;

    enum Layout { CANTILEVER, ONE_SIDED, CHAIN }

    record Scenario(String name, Layout layout, Vector3d velocity, boolean locked, double playerScale,
                    boolean assembleWorn) {}

    @GameTest(template = "empty", timeoutTicks = 260, batch = "rigid_gravity")
    public static void plateHoldsUnderGravity(GameTestHelper helper) {
        run(helper, new Scenario("gravity", Layout.CANTILEVER, STILL, true, 1.0, true), Result::rigid);
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "rigid_airflow")
    public static void plateHoldsInGlideAirflow(GameTestHelper helper) {
        run(helper, new Scenario("airflow", Layout.CANTILEVER, LEVEL, true, 1.0, true), result -> {
            result.rigid();
            result.sameAero();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "rigid_one_sided")
    public static void oneSidedPlateHoldsItsHinge(GameTestHelper helper) {
        run(helper, new Scenario("one_sided", Layout.ONE_SIDED, GLIDE, true, 1.0, true), Result::rigid);
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "rigid_free_hinge")
    public static void unlockedHingeStillSwings(GameTestHelper helper) {
        run(helper, new Scenario("free_hinge", Layout.ONE_SIDED, STILL, false, 1.0, true), result -> {
            result.rigid();
            result.expect(result.twistRange > Math.toRadians(10.0),
                    "unlocked hinge did not swing: twist range " + Math.toDegrees(result.twistRange) + "°");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "rigid_chain")
    public static void chainedBearingsHold(GameTestHelper helper) {
        run(helper, new Scenario("chain", Layout.CHAIN, GLIDE, true, 1.0, true), result -> {
            result.rigid();
            result.expect(result.joints >= 2, "expected two hosted joints, saw " + result.joints);
        });
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "rigid_before_wear")
    public static void plateAssembledBeforeWearingHolds(GameTestHelper helper) {
        run(helper, new Scenario("before_wear", Layout.CANTILEVER, GLIDE, true, 1.0, false), Result::rigid);
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "rigid_small_wearer")
    public static void plateHoldsOnSmallWearer(GameTestHelper helper) {
        run(helper, new Scenario("small_wearer", Layout.CANTILEVER, GLIDE, true, 0.5, true), Result::rigid);
    }

    @GameTest(template = "empty", timeoutTicks = 260, batch = "rigid_large_wearer")
    public static void plateHoldsOnLargeWearer(GameTestHelper helper) {
        run(helper, new Scenario("large_wearer", Layout.CANTILEVER, GLIDE, true, 2.0, true), Result::rigid);
    }

    static final class Result {
        final Scenario scenario;
        double gap;
        double axis;
        double anchor;
        double anchorTurn;
        double twistMin = Double.POSITIVE_INFINITY;
        double twistMax = Double.NEGATIVE_INFINITY;
        double twistRange;
        int joints;
        int members;
        double blockGap;
        double massBefore;
        double massAfter;
        double blockAxis;
        final List<SwivelBearingBlockEntity> bearings = new ArrayList<>();
        int samples;
        boolean anchoredMember;
        double[] dragBefore;
        double[] dragAfter;

        Result(Scenario scenario) {
            this.scenario = scenario;
        }

        void expect(boolean condition, String message) {
            if (!condition) throw new GameTestAssertException(scenario.name() + ": " + message);
        }

        void rigid() {
            expect(samples > 0, "no samples after assembly");
            expect(joints >= 1, "no hosted joint measured");
            expect(!anchoredMember, "a jointed plate was left anchored");
            expect(joints >= bearings.size(), "Pym tracks " + joints + " hosted joints for " + bearings.size() + " bearings");
            expect(gap < MAX_GAP, "joint gap " + gap + " site blocks");
            expect(blockGap < MAX_GAP, "hinge faces " + blockGap + " site blocks apart");
            expect(blockAxis < MAX_AXIS, "hinge faces bent " + Math.toDegrees(blockAxis) + "° apart");
            expect(axis < MAX_AXIS, "hinge axis bent " + Math.toDegrees(axis) + "°");
            expect(anchor < MAX_ANCHOR, "root slipped " + anchor + " site blocks from its anchor");
            expect(massAfter > 0.0, "worn build reports no physical mass");
            if (scenario.assembleWorn() && scenario.layout() != Layout.CHAIN)
                expect(Math.abs(massAfter - massBefore) <= 0.1 * massBefore,
                        "physical mass moved from " + massBefore + " to " + massAfter + " on assembly");
            expect(anchorTurn < MAX_ANCHOR_TURN, "root turned " + Math.toDegrees(anchorTurn) + "° from its anchor");
        }

        void sameAero() {
            expect(dragBefore != null && dragAfter != null, "no aero samples around assembly");
            double difference = 0.0;
            double size = 0.0;
            for (int i = 0; i < 9; i++) {
                difference += (dragAfter[i] - dragBefore[i]) * (dragAfter[i] - dragBefore[i]);
                size += dragBefore[i] * dragBefore[i];
            }
            expect(size > 0.0, "no aero drag before assembly");
            double relative = Math.sqrt(difference / size);
            expect(relative < 0.05, "harness aero changed by " + relative * 100.0 + "% on assembly");
        }

        String describe() {
            return String.format("[rigid] %-13s samples=%d members=%d joints=%d faces=%.5f/%.4f° gap=%.5f axis=%.4f° anchor=%.2e anchorTurn=%.2e° twistRange=%.2f° mass=%.4g->%.4g",
                    scenario.name(), samples, members, joints, blockGap, Math.toDegrees(blockAxis), gap, Math.toDegrees(axis), anchor, Math.toDegrees(anchorTurn),
                    Math.toDegrees(twistRange), massBefore, massAfter);
        }
    }

    private static void run(GameTestHelper helper, Scenario scenario, Consumer<Result> checks) {
        if (scenario.playerScale() != 1.0)
            helper.assertTrue(Pym.entities().pehkuiAvailable(), "wearer scale cases need Pehkui on the flight test runtime");
        ServerLevel level = helper.getLevel();
        ItemStack harness = new ItemStack(ModItems.PHYSICS_HARNESS.get());
        helper.assertTrue(Pieces.mount(harness, SPOT, new ItemStack(ModItems.HARD_POINT.get())), "mount refused");
        BuildHostBlockEntity host = FlightRig.mannequin(helper, Suit.of("rigid"));
        host.items().extractItem(1, 1, false);
        helper.assertTrue(host.items().insertItem(1, harness, false).isEmpty(), "physics harness refused");
        Result result = new Result(scenario);
        ServerPlayer[] wearer = new ServerPlayer[1];
        int[] tick = {0};
        BlockPos[] second = new BlockPos[1];
        int measureFrom = ASSEMBLE_AT + (scenario.layout() == Layout.CHAIN ? 6 : 0) + SETTLE;
        List<double[]> before = new ArrayList<>();
        List<double[]> after = new ArrayList<>();
        helper.onEachTick(() -> {
            ServerPlayer player = wearer[0];
            if (player == null) return;
            tick[0]++;
            Vector3d v = scenario.velocity();
            player.moveTo(player.getX() + v.x, player.getY() + v.y, player.getZ() + v.z, 0.0F, 0.0F);
            player.setDeltaMovement(v.x, v.y, v.z);
            FlightRig.Capture capture = (FlightRig.Capture) player.connection;
            capture.last = null;
            CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(player));
            HardPointPushPayload payload = capture.last;
            List<ServerSubLevel> worn = CarriedBuilds.worn(player);
            if (worn.isEmpty()) return;
            ServerSubLevel root = worn.getFirst();
            if (scenario.assembleWorn() && tick[0] == ASSEMBLE_AT) assemble(level, scenario, result, BuildSites.dummyOrigin(root, SPOT,
                    Pieces.offset(player.getItemBySlot(EquipmentSlot.CHEST), SPOT)).relative(OUT));
            if (scenario.layout() == Layout.CHAIN && tick[0] == ASSEMBLE_AT + 3) second[0] = buildSecond(level, result);
            if (scenario.layout() == Layout.CHAIN && tick[0] == ASSEMBLE_AT + 6) assemble(level, scenario, result, second[0]);
            if (payload != null && !payload.aero().isEmpty()) {
                if (tick[0] > ASSEMBLE_AT - SETTLE && tick[0] < ASSEMBLE_AT) before.add(payload.aero().drag().clone());
                if (tick[0] > measureFrom) after.add(payload.aero().drag().clone());
            }
            if (tick[0] == ASSEMBLE_AT - 1) result.massBefore = Hosted.mass(root);
            if (tick[0] > measureFrom) measure(level, result, root);
            if (tick[0] == END) {
                result.massAfter = Hosted.mass(root);
                result.dragBefore = mean(before);
                result.dragAfter = mean(after);
                result.twistRange = result.twistMax - result.twistMin;
                FlightLog.summary(result.describe());
                player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                wearer[0] = null;
                checks.accept(result);
                helper.succeed();
            }
        });
        helper.startSequence().thenExecuteAfter(3, () -> {
            ServerSubLevel root = rootOf(host);
            build(level, scenario, base(root, host));
        }).thenExecuteAfter(4, () -> {
            if (!scenario.assembleWorn()) assemble(level, scenario, result, base(rootOf(host), host));
        }).thenExecuteAfter(4, () -> {
            ItemStack worn = host.items().extractItem(1, 1, false);
            ServerPlayer player = FlightRig.wearer(helper, worn, "rigid_" + scenario.name());
            if (scenario.playerScale() != 1.0) {
                helper.assertTrue(Pym.entities().set(player, scenario.playerScale(), 0),
                        "Pym could not scale the wearer to " + scenario.playerScale());
                helper.assertTrue(Math.abs(Pym.entities().scaleOf(player) - scenario.playerScale()) < 1e-6,
                        "wearer scale did not apply: " + Pym.entities().scaleOf(player));
            }
            player.startFallFlying();
            player.setPose(Pose.FALL_FLYING);
            wearer[0] = player;
        });
    }

    private static void measure(ServerLevel level, Result result, ServerSubLevel root) {
        for (SwivelBearingBlockEntity bearing : result.bearings) {
            BlockPos pos = bearing.getBlockPos();
            BlockPos platePos = bearing.getPlatePos();
            if (platePos == null || bearing.getSubLevelID() == null)
                throw new GameTestAssertException(result.scenario.name() + ": bearing lost its plate at " + pos);
            if (!(Sable.HELPER.getContaining(level, pos) instanceof ServerSubLevel parent)
                    || !(SubLevelContainer.getContainer(level).getSubLevel(bearing.getSubLevelID()) instanceof ServerSubLevel plate))
                throw new GameTestAssertException(result.scenario.name() + ": bearing bodies missing at " + pos);
            Direction baseFacing = bearing.getBlockState().getValue(BlockStateProperties.FACING);
            Direction plateFacing = level.getBlockState(platePos).getValue(BlockStateProperties.FACING);
            Vector3d a = new Vector3d(baseFacing.getStepX(), baseFacing.getStepY(), baseFacing.getStepZ());
            Vector3d b = new Vector3d(plateFacing.getStepX(), plateFacing.getStepY(), plateFacing.getStepZ());
            var parentPose = Hosted.physical(parent);
            var platePose = Hosted.physical(plate);
            double gap = parentPose.transformPosition(new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).fma(0.25, a))
                    .distance(platePose.transformPosition(new Vector3d(platePos.getX() + 0.5, platePos.getY() + 0.5, platePos.getZ() + 0.5).fma(0.249, b)));
            double dot = parentPose.orientation().transform(new Vector3d(a)).normalize().dot(platePose.orientation().transform(new Vector3d(b)).normalize());
            result.blockGap = Math.max(result.blockGap, gap);
            result.blockAxis = Math.max(result.blockAxis, Math.acos(Math.min(1.0, Math.abs(dot))));
        }
        Hosted.AnchorError slip = Hosted.anchorError(root);
        if (slip == null) throw new GameTestAssertException(result.scenario.name() + ": worn root has no anchor reading");
        result.anchor = Math.max(result.anchor, slip.distance());
        result.anchorTurn = Math.max(result.anchorTurn, slip.angle());
        List<Hosted.JointError> joints = Hosted.jointErrors(root);
        result.members = Math.max(result.members, Hosted.members(root).size());
        result.joints = Math.max(result.joints, joints.size());
        for (Hosted.JointError joint : joints) {
            result.gap = Math.max(result.gap, joint.gap());
            if (Double.isFinite(joint.axis())) result.axis = Math.max(result.axis, joint.axis());
        }
        for (ServerSubLevel member : Hosted.members(root)) {
            if (Hosted.anchored(member)) result.anchoredMember = true;
            var a = Hosted.physical(root);
            var b = Hosted.physical(member);
            Quaterniond relative = new Quaterniond(a.orientation()).conjugate().mul(b.orientation());
            double along = relative.x * OUT.getStepX() + relative.y * OUT.getStepY() + relative.z * OUT.getStepZ();
            double twist = 2.0 * Math.atan2(along, relative.w);
            result.twistMin = Math.min(result.twistMin, twist);
            result.twistMax = Math.max(result.twistMax, twist);
            break;
        }
        result.samples++;
    }

    private static void build(ServerLevel level, Scenario scenario, BlockPos base) {
        BlockState bearing = SimBlocks.SWIVEL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, OUT);
        level.setBlock(base, bearing, 3);
        if (!scenario.locked()) level.setBlock(base.relative(Direction.WEST), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        BlockState sail = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("simulated:white_symmetric_sail")).defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        BlockPos front = base.relative(OUT);
        switch (scenario.layout()) {
            case CANTILEVER -> {
                for (int across = -3; across <= 3; across++)
                    for (int along = 0; along <= 6; along++)
                        level.setBlock(front.relative(SIDE, across).relative(OUT, along), sail, 3);
            }
            case ONE_SIDED -> {
                level.setBlock(front, sail, 3);
                for (int across = 1; across <= 4; across++)
                    for (int along = 0; along <= 4; along++)
                        level.setBlock(front.relative(SIDE, across).relative(OUT, along), sail, 3);
            }
            case CHAIN -> level.setBlock(front, Blocks.STONE.defaultBlockState(), 3);
        }
    }

    private static void assemble(ServerLevel level, Scenario scenario, Result result, BlockPos base) {
        SwivelBearingBlockEntity bearing = bearing(level, base);
        bearing.assemble();
        if (!bearing.isAssembled()) throw new GameTestAssertException(scenario.name() + ": bearing did not assemble at " + base);
        result.bearings.add(bearing);
    }

    private static BlockPos buildSecond(ServerLevel level, Result result) {
        BlockPos plate = result.bearings.getFirst().getPlatePos();
        if (plate == null) throw new GameTestAssertException(result.scenario.name() + ": first plate missing");
        BlockPos second = plate.relative(OUT).relative(SIDE);
        level.setBlock(second, SimBlocks.SWIVEL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, SIDE), 3);
        BlockState sail = BuiltInRegistries.BLOCK.get(ResourceLocation.parse("simulated:white_symmetric_sail")).defaultBlockState()
                .setValue(BlockStateProperties.AXIS, Direction.Axis.Y);
        for (int along = 1; along <= 5; along++)
            for (int across = -1; across <= 1; across++)
                level.setBlock(second.relative(SIDE, along).relative(OUT, across), sail, 3);
        return second;
    }

    private static SwivelBearingBlockEntity bearing(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SwivelBearingBlockEntity bearing) return bearing;
        throw new GameTestAssertException("bearing missing at " + pos + ": " + level.getBlockState(pos));
    }

    private static ServerSubLevel rootOf(BuildHostBlockEntity host) {
        BuildHostBlockEntity.Site site = site(host);
        ServerSubLevel root = BuildSites.live(site.hat());
        if (root == null) throw new GameTestAssertException("hard point plot missing");
        return root;
    }

    private static BuildHostBlockEntity.Site site(BuildHostBlockEntity host) {
        return host.sites().stream().filter(s -> s.bone() == SPOT).findFirst()
                .orElseThrow(() -> new GameTestAssertException("hard point site missing"));
    }

    private static BlockPos base(ServerSubLevel root, BuildHostBlockEntity host) {
        return BuildSites.dummyOrigin(root, SPOT, site(host).offset()).relative(OUT);
    }

    private static double[] mean(List<double[]> samples) {
        if (samples.isEmpty()) return null;
        double[] mean = new double[9];
        for (double[] sample : samples) for (int i = 0; i < 9; i++) mean[i] += sample[i] / samples.size();
        return mean;
    }
}
