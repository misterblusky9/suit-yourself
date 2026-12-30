package com.misterblusky9.suityourself.flight;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.WearerRig;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.api.physics.constraint.RotaryConstraintHandle;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.index.SimBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Quaterniondc;
import org.joml.Vector3d;

import java.lang.reflect.Field;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class HardPointBearingTests {
    private static final Bone SPOT = Bone.CHEST_BACK_CENTRE_2;
    private static final Suit HARNESS = Suit.of("bearing_chain", Suit.mount(SPOT, Suit.Part.BLOCK, 1));
    private static final Direction OUT = Direction.SOUTH;
    private static final Direction SECOND = Direction.EAST;

    @GameTest(template = "empty", timeoutTicks = 100, batch = "hardpoint_empty_bearing")
    public static void emptyPlateJoinsImmediately(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildHostBlockEntity host = FlightRig.mannequin(helper, HARNESS);
        helper.startSequence().thenExecuteAfter(3, () -> {
            placeBearing(level, base(host), OUT);
        }).thenExecuteAfter(8, () -> {
            ServerSubLevel root = root(host);
            helper.assertTrue(Hosted.isRoot(root), "hardpoint not hosted before assembly");
            BlockPos base = base(host);
            bearing(level, base).assemble();
            ServerSubLevel plate = checkJoint(helper, root, root, base);
            helper.assertTrue(Hosted.members(root).contains(plate), "empty plate not owned immediately");
        }).thenExecuteAfter(12, () -> {
            checkJoint(helper, root(host), root(host), base(host));
            host.items().extractItem(1, 1, false);
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 180, batch = "hardpoint_nested_bearing")
    public static void nestedWingJoinsImmediatelyAndSurvivesWear(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildHostBlockEntity host = FlightRig.mannequin(helper, HARNESS);
        ItemStack[] removed = new ItemStack[1];
        ServerPlayer[] wearer = new ServerPlayer[1];
        boolean[] checkLive = {false};
        helper.onEachTick(() -> {
            if (checkLive[0]) checkChain(helper, root(host), base(host));
            if (wearer[0] != null) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(wearer[0]));
        });
        helper.startSequence().thenExecuteAfter(3, () -> {
            BlockPos base = base(host);
            placeBearing(level, base, OUT);
            level.setBlock(base.relative(OUT), Blocks.STONE.defaultBlockState(), 3);
        }).thenExecuteAfter(8, () -> {
            ServerSubLevel root = root(host);
            helper.assertTrue(Hosted.isRoot(root), "hardpoint not hosted before assembly");
            BlockPos base = base(host);
            bearing(level, base).assemble();
            checkJoint(helper, root, root, base);
        }).thenExecuteAfter(3, () -> {
            BlockPos second = second(level, base(host));
            placeBearing(level, second, SECOND);
            level.setBlock(second.relative(SECOND), Blocks.STONE.defaultBlockState(), 3);
        }).thenExecuteAfter(3, () -> {
            bearing(level, second(level, base(host))).assemble();
            checkChain(helper, root(host), base(host));
            checkLive[0] = true;
        }).thenExecuteAfter(20, () -> {
            checkChain(helper, root(host), base(host));
            checkLive[0] = false;
            removed[0] = host.items().extractItem(1, 1, false);
            helper.assertTrue(!removed[0].isEmpty(), "harness was not recovered");
        }).thenExecuteAfter(4, () -> {
            helper.assertTrue(host.items().insertItem(1, removed[0], false).isEmpty(), "remount failed");
        }).thenExecuteAfter(20, () -> {
            checkChain(helper, root(host), base(host));
            removed[0] = host.items().extractItem(1, 1, false);
            wearer[0] = FlightRig.wearer(helper, removed[0], "bearing_chain");
        }).thenExecuteAfter(20, () -> {
            var roots = CarriedBuilds.worn(wearer[0]);
            helper.assertTrue(roots.size() == 1, "expected one worn hardpoint build");
            ServerSubLevel root = roots.getFirst();
            BlockPos base = BuildSites.dummyOrigin(root, SPOT, Pieces.offset(removed[0], SPOT)).relative(OUT);
            checkChain(helper, root, base);
            wearer[0].setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        }).thenExecuteAfter(3, () -> wearer[0] = null).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 20, batch = "hardpoint_rotation")
    public static void wearerFrameRotationDoesNotContainScale(GameTestHelper helper) {
        Vector3d origin = new Vector3d();
        Quaterniondc expected = WearerRig.frame(WearerRig.State.rest(origin, 0.73, 1.0), SPOT, null, origin, 0.0625).orientation();
        for (double scale : new double[] {0.5, 0.9375, 1.0, 2.0}) {
            Quaterniondc actual = WearerRig.frame(WearerRig.State.rest(origin, 0.73, scale), SPOT, null, origin, 0.0625).orientation();
            double norm = actual.x()*actual.x()+actual.y()*actual.y()+actual.z()*actual.z()+actual.w()*actual.w();
            double dot = actual.x()*expected.x()+actual.y()*expected.y()+actual.z()*expected.z()+actual.w()*expected.w();
            helper.assertTrue(Math.abs(norm - 1.0) < 1e-8, "non-unit wearer rotation at scale " + scale);
            helper.assertTrue(Math.abs(Math.abs(dot) - 1.0) < 1e-8, "wearer rotation changed with scale " + scale);
        }
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "hardpoint_cloned_bearing")
    public static void clonedBearingJointsItsOwnPlate(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildHostBlockEntity original = FlightRig.mannequin(helper, HARNESS);
        BuildHostBlockEntity copy = mannequin(helper, new BlockPos(4, 1, 1));
        ItemStack[] held = new ItemStack[1];
        boolean[] watch = {false};
        helper.onEachTick(() -> {
            if (watch[0]) checkHingeHeld(helper, copy);
        });
        helper.startSequence().thenExecuteAfter(3, () -> {
            BlockPos base = base(original);
            placeBearing(level, base, OUT);
            level.setBlock(base.relative(OUT), Blocks.STONE.defaultBlockState(), 3);
        }).thenExecuteAfter(8, () -> bearing(level, base(original)).assemble()).thenExecuteAfter(12, () -> {
            checkJoint(helper, root(original), root(original), base(original));
            ItemStack harness = original.items().extractItem(1, 1, false);
            ItemStack hardPoint = Pieces.unmount(harness, SPOT);
            ItemStack clone = BuildSites.duplicate(level, hardPoint);
            helper.assertTrue(clone != null, "hardpoint clone refused");
            ItemStack cloneHarness = harness.copy();
            helper.assertTrue(Pieces.mount(harness, SPOT, hardPoint) && Pieces.mount(cloneHarness, SPOT, clone),
                    "remount failed");
            helper.assertTrue(original.items().insertItem(1, harness, false).isEmpty(), "original remount refused");
            helper.assertTrue(copy.items().insertItem(1, cloneHarness, false).isEmpty(), "clone mount refused");
            watch[0] = true;
        }).thenExecuteAfter(30, () -> {
            ServerSubLevel first = checkJoint(helper, root(original), root(original), base(original));
            ServerSubLevel second = checkJoint(helper, root(copy), root(copy), base(copy));
            helper.assertTrue(first != second, "clone shares the original's plate");
            held[0] = copy.items().extractItem(1, 1, false);
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(copy.items().insertItem(1, held[0], false).isEmpty(), "clone remount refused");
        }).thenExecuteAfter(30, () -> {
            ServerSubLevel first = checkJoint(helper, root(original), root(original), base(original));
            ServerSubLevel second = checkJoint(helper, root(copy), root(copy), base(copy));
            helper.assertTrue(first != second, "reopened clone shares the original's plate");
        }).thenSucceed();
    }

    private static void checkHingeHeld(GameTestHelper helper, BuildHostBlockEntity host) {
        BuildHostBlockEntity.Site site = host.sites().stream().filter(s -> s.bone() == SPOT).findFirst().orElse(null);
        ServerSubLevel root = site == null || site.hat() == null ? null : BuildSites.live(site.hat());
        if (root == null || !Hosted.isRoot(root)) return;
        ServerLevel level = helper.getLevel();
        BlockPos pos = BuildSites.dummyOrigin(root, SPOT, site.offset()).relative(OUT);
        if (!(level.getBlockEntity(pos) instanceof SwivelBearingBlockEntity bearing) || bearing.getSubLevelID() == null
                || bearing.getPlatePos() == null) return;
        if (!(SubLevelContainer.getContainer(level).getSubLevel(bearing.getSubLevelID()) instanceof ServerSubLevel plate)
                || Hosted.rootOf(plate) != root || !level.getBlockState(bearing.getPlatePos()).is(SimBlocks.SWIVEL_BEARING_LINK_BLOCK.get()))
            return;
        BlockPos platePos = bearing.getPlatePos();
        Direction baseFacing = bearing.getBlockState().getValue(BlockStateProperties.FACING);
        Direction plateFacing = level.getBlockState(platePos).getValue(BlockStateProperties.FACING);
        Vector3d a = new Vector3d(baseFacing.getStepX(), baseFacing.getStepY(), baseFacing.getStepZ());
        Vector3d b = new Vector3d(plateFacing.getStepX(), plateFacing.getStepY(), plateFacing.getStepZ());
        var rootPose = Hosted.presented(root);
        var platePose = Hosted.presented(plate);
        if (rootPose == null || platePose == null) return;
        double gap = rootPose.transformPosition(new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5).fma(0.25, a))
                .distance(platePose.transformPosition(new Vector3d(platePos.getX() + 0.5, platePos.getY() + 0.5, platePos.getZ() + 0.5).fma(0.249, b)));
        double axis = rootPose.orientation().transform(a).normalize().dot(platePose.orientation().transform(b).normalize());
        helper.assertTrue(gap < 0.1, "reopened clone plate starts away from its hinge: " + gap + " world blocks");
        helper.assertTrue(axis > 0.95, "reopened clone plate starts turned off its hinge axis: " + axis);
    }

    private static BuildHostBlockEntity mannequin(GameTestHelper helper, BlockPos at) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 0, z, Blocks.STONE);
        var lower = com.misterblusky9.suityourself.block.ModBlocks.MANNEQUIN.get().defaultBlockState()
                .setValue(com.misterblusky9.suityourself.block.MannequinBlock.FACING, Direction.SOUTH);
        helper.setBlock(at, lower);
        helper.setBlock(at.above(), lower.setValue(com.misterblusky9.suityourself.block.MannequinBlock.HALF,
                net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        return helper.getBlockEntity(at);
    }

    private static BuildHostBlockEntity.Site site(BuildHostBlockEntity host) {
        return host.sites().stream().filter(s -> s.bone() == SPOT).findFirst()
                .orElseThrow(() -> new GameTestAssertException("hardpoint site missing"));
    }

    private static ServerSubLevel root(BuildHostBlockEntity host) {
        var root = BuildSites.live(site(host).hat());
        if (root == null) throw new GameTestAssertException("hardpoint plot missing");
        return root;
    }

    private static BlockPos base(BuildHostBlockEntity host) {
        return BuildSites.dummyOrigin(root(host), SPOT, site(host).offset()).relative(OUT);
    }

    private static void placeBearing(ServerLevel level, BlockPos pos, Direction direction) {
        level.setBlock(pos, SimBlocks.SWIVEL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, direction), 3);
    }

    private static SwivelBearingBlockEntity bearing(ServerLevel level, BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof SwivelBearingBlockEntity bearing) return bearing;
        throw new GameTestAssertException("bearing missing at " + pos);
    }

    private static BlockPos second(ServerLevel level, BlockPos first) {
        BlockPos plate = bearing(level, first).getPlatePos();
        if (plate == null) throw new GameTestAssertException("first plate position missing");
        return plate.relative(OUT).relative(SECOND);
    }

    private static void checkChain(GameTestHelper helper, ServerSubLevel root, BlockPos base) {
        ServerSubLevel first = checkJoint(helper, root, root, base);
        ServerSubLevel second = checkJoint(helper, root, first, second(helper.getLevel(), base));
        helper.assertTrue(first != second && Hosted.members(root).size() == 2, "expected exactly two distinct hosted plates");
        helper.assertTrue(helper.getLevel().getBlockState(bearing(helper.getLevel(), base).getPlatePos().relative(OUT)).is(Blocks.STONE), "first payload missing");
        helper.assertTrue(helper.getLevel().getBlockState(bearing(helper.getLevel(), second(helper.getLevel(), base)).getPlatePos().relative(SECOND)).is(Blocks.STONE), "second payload missing");
    }

    private static ServerSubLevel checkJoint(GameTestHelper helper, ServerSubLevel root, ServerSubLevel parent, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        SwivelBearingBlockEntity bearing = bearing(level, pos);
        helper.assertTrue(bearing.isAssembled(), "bearing not assembled at " + pos);
        helper.assertTrue(Sable.HELPER.getContaining(level, pos) == parent, "wrong parent plot at " + pos);
        var id = bearing.getSubLevelID();
        var platePos = bearing.getPlatePos();
        helper.assertTrue(id != null && platePos != null, "plate metadata missing at " + pos);
        var body = SubLevelContainer.getContainer(level).getSubLevel(id);
        if (!(body instanceof ServerSubLevel plate)) throw new GameTestAssertException("plate body missing at " + pos);
        helper.assertTrue(Hosted.rootOf(plate) == root && plate != parent, "incorrect plate ownership at " + pos);
        helper.assertTrue(Sable.HELPER.getContaining(level, platePos) == plate, "wrong plate plot at " + pos);
        helper.assertTrue(level.getBlockState(platePos).is(SimBlocks.SWIVEL_BEARING_LINK_BLOCK.get()), "link plate missing at " + pos);
        try {
            Field field = SwivelBearingBlockEntity.class.getDeclaredField("handle");
            field.setAccessible(true);
            helper.assertTrue(field.get(bearing) instanceof RotaryConstraintHandle handle && handle.isValid(), "missing live rotary constraint at " + pos);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
        Direction baseFacing = bearing.getBlockState().getValue(BlockStateProperties.FACING);
        Direction plateFacing = level.getBlockState(platePos).getValue(BlockStateProperties.FACING);
        Vector3d a = new Vector3d(baseFacing.getStepX(), baseFacing.getStepY(), baseFacing.getStepZ());
        Vector3d b = new Vector3d(plateFacing.getStepX(), plateFacing.getStepY(), plateFacing.getStepZ());
        Vector3d baseAnchor = new Vector3d(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5).fma(0.25, a);
        Vector3d plateAnchor = new Vector3d(platePos.getX()+0.5, platePos.getY()+0.5, platePos.getZ()+0.5).fma(0.249, b);
        var parentPose = Hosted.presented(parent);
        var platePose = Hosted.presented(plate);
        helper.assertTrue(parentPose != null && platePose != null, "missing presented hinge pose");
        double gap = parentPose.transformPosition(baseAnchor).distance(platePose.transformPosition(plateAnchor));
        double axisDot = parentPose.orientation().transform(a).normalize().dot(platePose.orientation().transform(b).normalize());
        helper.assertTrue(Double.isFinite(gap) && gap < 0.04, "hinge gap exceeds 0.04 world blocks: " + gap);
        helper.assertTrue(Double.isFinite(axisDot) && axisDot > 0.98, "hinge axes diverged: " + axisDot);
        return plate;
    }
}
