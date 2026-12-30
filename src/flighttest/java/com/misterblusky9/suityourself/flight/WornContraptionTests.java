package com.misterblusky9.suityourself.flight;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import dev.ryanhcode.sable.api.sublevel.KinematicContraption;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestSequence;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import org.joml.Matrix3d;
import org.joml.Vector3d;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class WornContraptionTests {
    private static final Bone SPOT = Bone.CHEST_BACK_CENTRE_2;
    private static final Direction OUT = Direction.SOUTH;
    private static final Suit HARNESS = Suit.of("worn_contraption", Suit.mount(SPOT, Suit.Part.BLOCK, 1));
    private static final Set<Zombie> BODIES = Collections.newSetFromMap(new WeakHashMap<>());

    static {
        Hosted.wornBy((subLevel, entity) -> entity instanceof Zombie && BODIES.contains(entity));
    }

    private static final class Rig {
        private BuildHostBlockEntity host;
        private BlockPos bearing;
        private ServerPlayer wearer;
        private Zombie body;
        private Vec3 start;
        private int turned;

        private ServerSubLevel build() {
            return CarriedBuilds.worn(wearer).getFirst();
        }
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "worn_contraption_wearer")
    public static void wornContraptionLeavesItsWearerAlone(GameTestHelper helper) {
        push(helper, true);
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "worn_contraption_bystander")
    public static void wornContraptionStillPushesOthers(GameTestHelper helper) {
        push(helper, false);
    }

    private static void push(GameTestHelper helper, boolean worn) {
        Rig rig = new Rig();
        wear(helper, rig, Blocks.STONE.defaultBlockState()).thenExecuteAfter(20, () -> {
            contraption(rig);
            Zombie body = new Zombie(EntityType.ZOMBIE, helper.getLevel());
            body.setNoAi(true);
            body.setNoGravity(true);
            body.setInvulnerable(true);
            rig.start = rig.wearer.position();
            body.setPos(rig.start);
            if (worn) BODIES.add(body);
            helper.getLevel().addFreshEntity(body);
            rig.body = body;
        }).thenExecuteAfter(10, () -> {
            double moved = rig.body.position().distanceTo(rig.start);
            rig.body.discard();
            if (worn) helper.assertTrue(moved == 0.0, "a worn contraption pushed its wearer " + moved + " blocks");
            else helper.assertTrue(moved > 0.1, "a worn contraption no longer pushes others: " + moved);
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "worn_contraption_sail")
    public static void sailOnAWornContraptionPushesFromWhereItIs(GameTestHelper helper) {
        Rig rig = new Rig();
        BlockState sail = block("create:white_sail").setValue(BlockStateProperties.FACING, Direction.UP);
        wear(helper, rig, sail).thenExecuteAfter(20, () -> rig.turned = 0).thenExecuteFor(40, () -> {
            ServerSubLevel build = rig.build();
            AbstractContraptionEntity contraption = contraption(rig);
            Hosted.Aero aero = Hosted.aero(build);
            Vector3d about = new Vector3d(rig.wearer.getX(), rig.wearer.getY() + 1.0, rig.wearer.getZ());
            double arm = size(Hosted.aeroMoment(build, about).drag()) / size(new Matrix3d(aero.drag()));
            helper.assertTrue(arm < 2.0, "the sail acts " + arm + " blocks from its wearer");
            Vec3 normal = ((KinematicContraption) contraption).sable$liftProviders().values().iterator().next().dir();
            Vec3 turned = contraption.applyRotation(normal, 1.0F);
            Vector3d expected = build.logicalPose().orientation().transform(new Vector3d(turned.x, turned.y, turned.z));
            double along = new Vector3d(aero.lift()).normalize().dot(expected);
            helper.assertTrue(along > 0.95, "the sail lifts " + Math.toDegrees(Math.acos(along)) + " degrees off its facing");
            if (turned.dot(normal) < 0.0) rig.turned++;
        }).thenExecute(() -> helper.assertTrue(rig.turned > 0, "the contraption never turned past 90 degrees")).thenSucceed();
    }

    private static GameTestSequence wear(GameTestHelper helper, Rig rig, BlockState payload) {
        ServerLevel level = helper.getLevel();
        rig.host = FlightRig.mannequin(helper, HARNESS);
        helper.onEachTick(() -> {
            if (rig.wearer != null) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(rig.wearer));
        });
        return helper.startSequence().thenExecuteAfter(3, () -> {
            BuildHostBlockEntity.Site site = rig.host.sites().stream().filter(s -> s.bone() == SPOT).findFirst().orElseThrow();
            BlockPos base = BuildSites.dummyOrigin(BuildSites.live(site.hat()), SPOT, site.offset()).relative(OUT);
            rig.bearing = base.relative(OUT);
            level.setBlock(base, block("create:creative_motor").setValue(BlockStateProperties.FACING, OUT), 3);
            level.setBlock(rig.bearing, block("create:mechanical_bearing").setValue(BlockStateProperties.FACING, OUT), 3);
            level.setBlock(rig.bearing.relative(OUT), payload, 3);
        }).thenExecuteAfter(10, () -> {
            if (!(level.getBlockEntity(rig.bearing) instanceof MechanicalBearingBlockEntity bearing))
                throw new GameTestAssertException("no mechanical bearing on the build");
            if (bearing.getMovedContraption() == null) bearing.assemble();
            helper.assertTrue(bearing.getMovedContraption() != null, "the bearing did not assemble");
        }).thenExecuteAfter(5, () ->
                rig.wearer = FlightRig.wearer(helper, rig.host.items().extractItem(1, 1, false), "worn_contraption"));
    }

    private static AbstractContraptionEntity contraption(Rig rig) {
        for (KinematicContraption found : rig.build().getPlot().getContraptions())
            if (found instanceof AbstractContraptionEntity contraption && contraption.isAlive()) return contraption;
        throw new GameTestAssertException("the worn build has no contraption");
    }

    private static double size(Matrix3d m) {
        Vector3d column = new Vector3d();
        double sum = 0.0;
        for (int i = 0; i < 3; i++) sum += m.getColumn(i, column).lengthSquared();
        return Math.sqrt(sum);
    }

    private static BlockState block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)).defaultBlockState();
    }
}
