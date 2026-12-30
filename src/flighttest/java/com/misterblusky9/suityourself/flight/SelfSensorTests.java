package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.compat.create.SelfSensorBlockEntity;
import com.misterblusky9.suityourself.compat.create.SelfSensors;
import com.misterblusky9.suityourself.build.WearerRig;
import com.misterblusky9.suityourself.compat.simulated.HandheldDiagrams;
import com.misterblusky9.suityourself.compat.simulated.HardPointDiagrams;
import com.simibubi.create.api.behaviour.display.DisplaySource;
import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.api.registry.CreateBuiltInRegistries;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import dev.simulated_team.simulated.content.entities.diagram.DiagramConfig;
import org.joml.Vector3d;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class SelfSensorTests {
    private static final Bone SPOT = Bone.CHEST_BACK_CENTRE_2;
    private static final Direction OUT = Direction.SOUTH;
    private static final Suit HARNESS = Suit.of("self_sensor", Suit.mount(SPOT, Suit.Part.BLOCK, 1));

    @GameTest(template = "empty", timeoutTicks = 300, batch = "self_sensor")
    public static void selfSensorReadsOnlyItsWearer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildHostBlockEntity host = FlightRig.mannequin(helper, HARNESS);
        BlockPos[] at = new BlockPos[3];
        ServerPlayer[] wearer = new ServerPlayer[1];
        helper.onEachTick(() -> {
            if (wearer[0] == null) return;
            wearer[0].tickCount++;
            NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(wearer[0]));
        });
        helper.startSequence().thenExecuteAfter(3, () -> {
            BuildHostBlockEntity.Site site = host.sites().stream().filter(s -> s.bone() == SPOT).findFirst().orElseThrow();
            at[0] = BuildSites.dummyOrigin(BuildSites.live(site.hat()), SPOT, site.offset()).relative(OUT);
            at[1] = at[0].relative(Direction.EAST);
            at[2] = helper.absolutePos(new BlockPos(1, 1, 1));
            BlockState block = SelfSensors.BLOCK.get().defaultBlockState();
            level.setBlock(at[0], block.setValue(DisplayLinkBlock.FACING, OUT), 3);
            level.setBlock(at[1], Blocks.REDSTONE_LAMP.defaultBlockState(), 3);
            level.setBlock(at[2], block.setValue(DisplayLinkBlock.FACING, Direction.UP), 3);
            source(level, at[0], "sprinting");
            source(level, at[2], "sprinting");
            helper.assertTrue(DisplaySource.getAll(level, at[0]).isEmpty(), "a Display Link can read a Self-Sensor");
            helper.assertTrue(DisplayTarget.get(level, at[0]) == null, "a Display Link can target a Self-Sensor");
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(!powered(level, at[0]), "the interface fired on a mannequin");
            wearer[0] = FlightRig.wearer(helper, host.items().extractItem(1, 1, false), "self_sensor");
            wearer[0].setSprinting(true);
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(powered(level, at[0]), "the worn interface ignored its sprinting wearer");
            helper.assertTrue(level.getBlockState(at[1]).getValue(RedstoneLampBlock.LIT), "the worn interface lit nothing");
            helper.assertTrue(!powered(level, at[2]), "an interface in the world read a player");
            wearer[0].setSprinting(false);
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(!powered(level, at[0]), "the interface stayed on after sprinting stopped");
            source(level, at[0], "jumping");
            wearer[0].setOnGround(true);
            wearer[0].jumpFromGround();
            wearer[0].setOnGround(false);
        }).thenExecuteAfter(2, () -> {
            helper.assertTrue(powered(level, at[0]), "the interface missed a jump");
            wearer[0].setOnGround(true);
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(!powered(level, at[0]), "the jump never ended on landing");
            source(level, at[0], "in_flight");
            wearer[0].getAbilities().flying = true;
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(powered(level, at[0]), "the interface missed flight");
            wearer[0].getAbilities().flying = false;
            source(level, at[0], "worn");
            source(level, at[2], "worn");
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(signal(level, at[0]) == 15, "the worn sensor did not know it was worn");
            helper.assertTrue(signal(level, at[2]) == 0, "a sensor in the world thought it was worn");
            BlockPos wire = at[0].relative(Direction.WEST);
            level.setBlock(wire.below(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(wire, Blocks.REDSTONE_WIRE.defaultBlockState(), 3);
            source(level, at[0], "health");
            wearer[0].setHealth(wearer[0].getMaxHealth());
        }).thenExecuteAfter(5, () -> {
            health(helper, level, at[0], 15);
            wearer[0].setHealth(wearer[0].getMaxHealth() / 2.0F);
        }).thenExecuteAfter(5, () -> {
            health(helper, level, at[0], 8);
            source(level, at[0], "walking");
            wearer[0].setOnGround(true);
        }).thenExecuteAfter(10, () -> {
            helper.assertTrue(signal(level, at[0]) == 0, "a standing wearer read as walking");
        }).thenSucceed();
    }

    @GameTest(template = "empty", batch = "self_sensor")
    public static void oldPartsLoadAsSelfSensors(GameTestHelper helper) {
        for (String old : new String[] {"player_interface", "suit_controller_redstone", "suit_controller_walking", "suit_controller_health"}) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath("suityourself", old);
            helper.assertTrue(BuiltInRegistries.BLOCK.get(id) == SelfSensors.BLOCK.get(), old + " is not a Self-Sensor block");
            helper.assertTrue(BuiltInRegistries.ITEM.get(id) == SelfSensors.ITEM.get(), old + " is not a Self-Sensor item");
        }
        for (String old : new String[] {"player_interface", "suit_controller_module"})
            helper.assertTrue(BuiltInRegistries.BLOCK_ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("suityourself", old))
                    == SelfSensors.BLOCK_ENTITY.get(), old + " is not a Self-Sensor block entity");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "self_sensor")
    public static void handheldDiagramFacesTheWearer(GameTestHelper helper) {
        DiagramConfig fresh = HandheldDiagrams.read(null, helper.getLevel());
        WearerRig.State figure = WearerRig.State.of(FlightRig.wearer(helper, ItemStack.EMPTY, "diagram_face"), 1.0F);
        Vector3d camera = new Vector3d(0.0D, 0.0D, 1.0D).rotateY(Math.toRadians(fresh.yaw()));
        HardPointDiagrams.torso(figure).orientation().transform(camera);
        Vec3 face = Vec3.directionFromRotation(0.0F, (float) figure.bodyYaw());
        double facing = camera.dot(face.x, face.y, face.z);
        helper.assertTrue(facing > 0.99D, "the diagram does not look at the face: " + facing);
        CompoundTag turned = HandheldDiagrams.write(fresh);
        turned.putDouble("yaw", 90.0D);
        helper.assertTrue(HandheldDiagrams.read(turned, helper.getLevel()).yaw() == 90.0D, "a chosen angle was lost");
        helper.succeed();
    }

    private static int signal(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getSignal(level, pos, Direction.UP);
    }

    private static void health(GameTestHelper helper, ServerLevel level, BlockPos pos, int expected) {
        int wire = level.getBlockState(pos.relative(Direction.WEST)).getValue(RedStoneWireBlock.POWER);
        helper.assertTrue(signal(level, pos) == expected && wire == expected,
                "health gave " + signal(level, pos) + " and its wire " + wire + ", not " + expected);
    }

    private static void source(ServerLevel level, BlockPos pos, String name) {
        SelfSensorBlockEntity blockEntity = (SelfSensorBlockEntity) level.getBlockEntity(pos);
        blockEntity.activeSource = CreateBuiltInRegistries.DISPLAY_SOURCE.get(
                ResourceLocation.fromNamespaceAndPath("suityourself", name));
    }

    private static boolean powered(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos).getValue(DisplayLinkBlock.POWERED);
    }
}
