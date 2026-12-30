package com.misterblusky9.suityourself.flight;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.item.ModItems;
import dev.ryanhcode.sable.api.sublevel.SubLevelContainer;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.simulated_team.simulated.content.blocks.swivel_bearing.SwivelBearingBlockEntity;
import dev.simulated_team.simulated.index.SimBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Vector3d;

import java.util.Map;
import java.util.TreeMap;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class HostedRootDriftTests {
    private static final Bone SPOT = Bone.CHEST_BACK_CENTRE_2;
    private static final Direction OUT = Direction.SOUTH;
    private static final double MAX_DRIFT = 1.0E-3;

    private static final class Rig {
        BuildHostBlockEntity host;
        ServerPlayer wearer;
        BlockPos base;
        SwivelBearingBlockEntity first;
        Vector3d rootHome;
        Vector3d plateHome;
        int tick;
        final Map<String, Map<String, Integer>> sent = new TreeMap<>();
        final Map<String, double[]> drift = new TreeMap<>();
    }

    @GameTest(template = "empty", timeoutTicks = 320, batch = "root_drift_worn")
    public static void wornRootStaysPut(GameTestHelper helper) {
        run(helper, true);
    }

    @GameTest(template = "empty", timeoutTicks = 320, batch = "root_drift_stand")
    public static void standRootStaysPut(GameTestHelper helper) {
        run(helper, false);
    }

    private static void run(GameTestHelper helper, boolean worn) {
        ServerLevel level = helper.getLevel();
        ItemStack harness = new ItemStack(ModItems.PHYSICS_HARNESS.get());
        helper.assertTrue(Pieces.mount(harness, SPOT, new ItemStack(ModItems.HARD_POINT.get())), "mount refused");
        Rig rig = new Rig();
        rig.host = FlightRig.mannequin(helper, Suit.of("drift"));
        rig.host.items().extractItem(1, 1, false);
        helper.assertTrue(rig.host.items().insertItem(1, harness, false).isEmpty(), "harness refused");
        helper.startSequence().thenExecuteAfter(3, () -> {
            BuildHostBlockEntity.Site site = site(rig);
            rig.base = BuildSites.dummyOrigin(BuildSites.live(site.hat()), SPOT, site.offset()).relative(OUT);
            bearing(level, rig.base);
        }).thenExecuteAfter(8, () -> {
            if (worn) rig.wearer = FlightRig.wearer(helper, rig.host.items().extractItem(1, 1, false), "drift");
            helper.onEachTick(() -> tick(helper, rig));
        });
    }

    private static BuildHostBlockEntity.Site site(Rig rig) {
        return rig.host.sites().stream().filter(s -> s.bone() == SPOT).findFirst().orElseThrow();
    }

    private static void bearing(ServerLevel level, BlockPos pos) {
        level.setBlock(pos, SimBlocks.SWIVEL_BEARING.getDefaultState().setValue(BlockStateProperties.FACING, OUT), 3);
        level.setBlock(pos.relative(OUT), Blocks.STONE.defaultBlockState(), 3);
        level.setBlock(pos.relative(OUT, 2), Blocks.STONE.defaultBlockState(), 3);
    }

    private static SwivelBearingBlockEntity at(ServerLevel level, BlockPos pos) {
        return (SwivelBearingBlockEntity) level.getBlockEntity(pos);
    }

    private static ServerSubLevel root(Rig rig) {
        if (rig.wearer == null) return BuildSites.live(site(rig).hat());
        return CarriedBuilds.worn(rig.wearer).stream().findFirst().orElse(null);
    }

    private static void tick(GameTestHelper helper, Rig rig) {
        ServerLevel level = helper.getLevel();
        if (rig.tick < 0) return;
        rig.tick++;
        ServerSubLevel before = root(rig);
        int early = rig.tick - 10;
        if (before != null && early >= 20) measure(level, rig, before, "0 before present");
        FlightRig.Capture capture = rig.wearer == null ? null : (FlightRig.Capture) rig.wearer.connection;
        if (capture != null) capture.last = null;
        if (rig.wearer != null) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(rig.wearer));
        ServerSubLevel root = root(rig);
        helper.assertTrue(root != null, "the build is gone");
        if (rig.tick < 10) return;
        int t = rig.tick - 10;
        String phase = t < 20 ? null : t < 30 ? "1 still" : t < 42 ? "2 place on root" : t < 56 ? "3 break on root"
                : t < 70 ? "4 place on plate" : t < 84 ? "5 break on plate" : t < 88 ? "6 bearing on plate"
                : t < 128 ? "7 assemble cycles on plate" : t < 168 ? "8 assemble cycles on root" : "9 after";
        if (phase != null) measure(level, rig, root, phase);
        if (phase != null && capture != null) {
            capture.sent.forEach((name, count) -> rig.sent.computeIfAbsent(phase, ignored -> new TreeMap<>()).merge(name, count, Integer::sum));
        }
        if (capture != null) capture.sent.clear();
        if (t == 0) {
            rig.first = at(level, rig.base);
            rig.first.assemble();
            helper.assertTrue(rig.first.isAssembled(), "the first bearing did not assemble");
        }
        if (t >= 30 && t < 40 && t % 2 == 0)
            level.setBlock(rig.base.relative(Direction.WEST, 1 + (t - 30) / 2), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        if (t >= 42 && t < 52 && t % 2 == 0)
            level.setBlock(rig.base.relative(Direction.WEST, 5 - (t - 42) / 2), Blocks.AIR.defaultBlockState(), 3);
        BlockPos plate = rig.first.getPlatePos().relative(OUT);
        if (t >= 56 && t < 66 && t % 2 == 0)
            level.setBlock(plate.relative(Direction.WEST, 1 + (t - 56) / 2), Blocks.IRON_BLOCK.defaultBlockState(), 3);
        if (t >= 70 && t < 80 && t % 2 == 0)
            level.setBlock(plate.relative(Direction.WEST, 5 - (t - 70) / 2), Blocks.AIR.defaultBlockState(), 3);
        if (t == 84) {
            level.setBlock(plate.relative(Direction.EAST), Blocks.STONE.defaultBlockState(), 3);
            bearing(level, plate.relative(Direction.EAST, 2));
        }
        if (t == 124) bearing(level, rig.base.relative(Direction.EAST));
        if (t >= 88 && t < 164 && t % 4 == 0 && t != 124) {
            SwivelBearingBlockEntity cycled = at(level, t < 128 ? plate.relative(Direction.EAST, 2) : rig.base.relative(Direction.EAST));
            if (cycled.isAssembled()) cycled.disassemble();
            else {
                cycled.assemble();
                helper.assertTrue(cycled.isAssembled(), "the cycled bearing did not assemble at " + t);
            }
        }
        if (t < 180) return;
        rig.tick = -1;
        rig.sent.forEach((name, counts) -> FlightLog.summary("[sent] " + name + " " + counts));
        StringBuilder bad = new StringBuilder();
        String kind = rig.wearer == null ? "stand" : "worn";
        rig.drift.forEach((name, d) -> {
            FlightLog.summary(String.format("[drift] %-5s %-28s root=%.5f plate=%.5f last=%.5f samples=%d", kind, name, d[0], d[1], d[3], (int) d[2]));
            if (d[0] > MAX_DRIFT || d[1] > MAX_DRIFT) bad.append(name).append(' ');
        });
        helper.assertTrue(bad.isEmpty(), kind + " root or plate moved during: " + bad);
        helper.succeed();
    }

    private static void measure(ServerLevel level, Rig rig, ServerSubLevel root, String phase) {
        if (!Hosted.isRoot(root)) {
            rig.drift.computeIfAbsent(phase + " UNHOSTED", ignored -> new double[4])[2]++;
            return;
        }
        if (!(SubLevelContainer.getContainer(level).getSubLevel(rig.first.getSubLevelID()) instanceof ServerSubLevel plate)) return;
        Vector3d anchor = root.logicalPose().transformPosition(centre(rig.base));
        Vector3d joint = plate.logicalPose().transformPosition(centre(rig.first.getPlatePos()));
        if (rig.rootHome == null) {
            rig.rootHome = anchor;
            rig.plateHome = joint;
        }
        double[] d = rig.drift.computeIfAbsent(phase, ignored -> new double[4]);
        d[0] = Math.max(d[0], anchor.distance(rig.rootHome));
        d[1] = Math.max(d[1], joint.distance(rig.plateHome));
        d[2]++;
        d[3] = joint.distance(rig.plateHome);
    }

    private static Vector3d centre(BlockPos pos) {
        return new Vector3d(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
    }

    private HostedRootDriftTests() {}
}
