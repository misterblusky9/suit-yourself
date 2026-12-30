package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.HatDummyBlock;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.ShaftedHardPointBlock;
import com.misterblusky9.suityourself.build.ShaftedHardPointBlockEntity;
import com.misterblusky9.suityourself.item.ModItems;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class ShaftedHardPointTests {
    private static final Bone FIRST = Bone.CHEST_BACK_CENTRE_2;
    private static final Bone SECOND = Bone.CHEST_FRONT_CENTRE_UPPER;
    private static final int AIR = 500;
    private static final BlockState FLOOR_LEVER = Blocks.LEVER.defaultBlockState()
            .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.FLOOR);

    @GameTest(template = "empty", timeoutTicks = 400, batch = "shafted_hard_point")
    public static void shaftTurnsOnlyOnItsWearersAir(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildHostBlockEntity host = FlightRig.mannequin(helper, Suit.of("shafted"));
        ItemStack[] tank = {new ItemStack(AllItems.COPPER_BACKTANK.get())};
        tank[0].set(AllDataComponents.BACKTANK_AIR, AIR);
        for (Bone bone : new Bone[] {FIRST, SECOND})
            helper.assertTrue(Pieces.mount(tank[0], bone, new ItemStack(ModItems.HARD_POINT.get())), "a backtank takes Hard Points");
        host.items().extractItem(1, 1, false);
        helper.assertTrue(host.items().insertItem(1, tank[0], false).isEmpty(), "the mannequin takes the backtank");
        ServerPlayer player = FlightRig.wearer(helper, ItemStack.EMPTY, "shafted");
        boolean[] ticking = new boolean[1];
        int[] air = new int[1];
        helper.onEachTick(() -> {
            if (ticking[0]) NeoForge.EVENT_BUS.post(new PlayerTickEvent.Post(player));
        });
        helper.startSequence().thenExecuteAfter(3, () -> {
            for (Bone bone : new Bone[] {FIRST, SECOND}) {
                BlockPos at = mount(host, bone);
                helper.assertTrue(HatDummyBlock.isHardPoint(level.getBlockState(at)), "a plain Hard Point to start with");
                click(level, player, at, new ItemStack(Items.STICK));
                helper.assertTrue(!shafted(level, at), "only a shaft converts it");
                click(level, player, at, AllBlocks.SHAFT.asStack(2));
                helper.assertTrue(shafted(level, at), "a shaft converts it");
                helper.assertTrue(player.getMainHandItem().getCount() == 1, "one shaft is used");
                level.setBlock(at.relative(Direction.NORTH), AllBlocks.SHAFT.getDefaultState()
                        .setValue(BlockStateProperties.AXIS, Direction.Axis.Z), 3);
                level.setBlock(at.above(), FLOOR_LEVER, 3);
                level.setBlock(at.west(), Blocks.REDSTONE_LAMP.defaultBlockState(), 3);
                level.setBlock(at.east(), Blocks.REDSTONE_WALL_TORCH.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST), 3);
                level.setBlock(at.below(), Blocks.LEVER.defaultBlockState()
                        .setValue(BlockStateProperties.ATTACH_FACE, AttachFace.CEILING), 3);
            }
        }).thenExecuteAfter(25, () -> {
            BlockPos first = mount(host, FIRST);
            helper.assertTrue(level.getBlockState(first.above()).is(Blocks.LEVER), "a lever fell off its top");
            helper.assertTrue(level.getBlockState(first.below()).is(Blocks.LEVER), "a lever fell off its underside");
            helper.assertTrue(level.getBlockState(first.east()).is(Blocks.REDSTONE_WALL_TORCH), "a torch fell off its side");
            helper.assertTrue(!powered(level, first), "it is powered with no signal");
            pull(level, player, first);
            helper.assertTrue(powered(level, first), "a lever does not power it");
            helper.assertTrue(level.getBlockState(first.west()).getValue(BlockStateProperties.LIT), "it does not pass the signal on");
            level.setBlock(first.above(), Blocks.REDSTONE_WIRE.defaultBlockState(), 3);
            helper.assertTrue(level.getBlockState(first.above()).is(Blocks.REDSTONE_WIRE), "dust does not stay on it");
            helper.assertTrue(!powered(level, first), "it kept its power without a signal");
            level.setBlock(first.above(), FLOOR_LEVER, 3);
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(speed(level, mount(host, FIRST)) == 0, "it turned on a mannequin");
            helper.assertTrue(speed(level, mount(host, FIRST).north()) == 0, "it drove its build on a mannequin");
            level.setBlock(mount(host, FIRST), Blocks.AIR.defaultBlockState(), 3);
            helper.assertTrue(shafted(level, mount(host, FIRST)), "it could be replaced on a mannequin");
            tank[0] = host.items().extractItem(1, 1, false);
            helper.assertTrue(air(tank[0]) == AIR, "the mannequin used air");
            player.setItemSlot(EquipmentSlot.CHEST, tank[0]);
            ticking[0] = true;
        }).thenExecuteAfter(45, () -> {
            for (Bone bone : new Bone[] {FIRST, SECOND}) {
                BlockPos at = worn(tank[0], player, bone);
                helper.assertTrue(speed(level, at) == 0 && speed(level, at.north()) == 0, "it turned with no signal");
                pull(level, player, at);
            }
            helper.assertTrue(air(tank[0]) == AIR, "it used air with no signal");
        }).thenExecuteAfter(5, () -> {
            for (Bone bone : new Bone[] {FIRST, SECOND}) {
                BlockPos at = worn(tank[0], player, bone);
                helper.assertTrue(shafted(level, at), "the worn build lost its shaft");
                helper.assertTrue(speed(level, at) == ShaftedHardPointBlockEntity.SPEED, "it idles on a full backtank: " + speed(level, at));
                helper.assertTrue(speed(level, at.north()) == ShaftedHardPointBlockEntity.SPEED, "it drives nothing");
                level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
                helper.assertTrue(shafted(level, at), "it could be replaced while worn");
                level.getBlockState(at).randomTick(level, at, level.random);
                helper.assertTrue(shafted(level, at), "it decayed while worn");
            }
            air[0] = air(tank[0]);
        }).thenExecuteAfter(100, () -> {
            helper.assertTrue(air[0] - air(tank[0]) == 5, "100 ticks used " + (air[0] - air(tank[0])) + " air, not 5");
            tank[0].set(AllDataComponents.BACKTANK_AIR, 0);
        }).thenExecuteAfter(5, () -> {
            BlockPos at = worn(tank[0], player, FIRST);
            helper.assertTrue(speed(level, at) == 0 && speed(level, at.north()) == 0, "it turned on an empty backtank");
            tank[0].set(AllDataComponents.BACKTANK_AIR, AIR);
        }).thenExecuteAfter(5, () -> {
            BlockPos at = worn(tank[0], player, FIRST);
            helper.assertTrue(speed(level, at.north()) != 0, "it did not restart on fresh air");
            pull(level, player, at);
        }).thenExecuteAfter(5, () -> {
            BlockPos at = worn(tank[0], player, FIRST);
            helper.assertTrue(speed(level, at) == 0 && speed(level, at.north()) == 0, "it kept turning with the signal off");
            pull(level, player, at);
        }).thenExecuteAfter(5, () -> {
            helper.assertTrue(speed(level, worn(tank[0], player, FIRST).north()) != 0, "it did not restart on a signal");
            ticking[0] = false;
            player.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
        }).thenExecuteAfter(5, () -> {
            int left = air(tank[0]);
            helper.assertTrue(host.items().insertItem(1, tank[0], false).isEmpty(), "the backtank goes back");
            air[0] = left;
        }).thenExecuteAfter(25, () -> {
            BlockPos at = mount(host, FIRST);
            helper.assertTrue(shafted(level, at), "the shaft did not come back to the mannequin");
            helper.assertTrue(speed(level, at) == 0 && speed(level, at.north()) == 0, "it kept turning off its wearer");
            helper.assertTrue(air(host.stackIn(1)) == air[0], "it used air off its wearer");
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.getInventory().clearContent();
            player.setShiftKeyDown(true);
            click(level, player, at, AllItems.WRENCH.asStack());
            player.setShiftKeyDown(false);
            helper.assertTrue(HatDummyBlock.isHardPoint(level.getBlockState(at)) && !shafted(level, at), "a wrench takes the shaft off");
            helper.assertTrue(level.getBlockEntity(at) == null, "the plain Hard Point kept a block entity");
            helper.assertTrue(player.getInventory().countItem(AllBlocks.SHAFT.asItem()) == 1, "the shaft comes back");
            helper.assertTrue(shafted(level, mount(host, SECOND)), "the wrench took both shafts");
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 200, batch = "shafted_hard_point_release")
    public static void releasedBuildLeavesTheShaftBehind(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(4, 1, 4));
        level.setBlock(pos, ModBlocks.BLUEPRINTING_TABLE.get().defaultBlockState(), 3);
        BuildHostBlockEntity table = (BuildHostBlockEntity) level.getBlockEntity(pos);
        ServerPlayer player = FlightRig.wearer(helper, ItemStack.EMPTY, "shaft_release");
        table.place(player, 0, new ItemStack(ModItems.HARD_POINT.get()));
        helper.startSequence().thenExecuteAfter(3, () -> {
            BlockPos at = mount(table, Bone.HARD_POINT);
            click(level, player, at, AllBlocks.SHAFT.asStack());
            helper.assertTrue(shafted(level, at), "a loose Hard Point takes a shaft");
            helper.assertTrue(table.release(player, build -> true) == null, "a lone shaft is not a build to release");
            helper.assertTrue(shafted(level, at), "a refused release lost the shaft");
            level.setBlock(at.north(), Blocks.STONE.defaultBlockState(), 3);
            level.setBlock(at.above(), FLOOR_LEVER, 3);
            pull(level, player, at);
        }).thenExecuteAfter(3, () -> {
            BlockPos at = mount(table, Bone.HARD_POINT);
            helper.assertTrue(table.release(player, build -> false) == null, "a refused build was released");
            helper.assertTrue(shafted(level, at), "a refused release lost the shaft");
            helper.assertTrue(level.getBlockState(at.above()).is(Blocks.LEVER), "a refused release dropped the lever");
        }).thenExecuteAfter(3, () -> {
            helper.assertTrue(powered(level, mount(table, Bone.HARD_POINT)), "a refused release lost the signal");
            ServerSubLevel released = table.release(player, build -> true);
            helper.assertTrue(released != null, "the build is released");
            var bounds = released.getPlot().getBoundingBox();
            int blocks = 0;
            for (BlockPos at : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(), bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
                BlockState state = level.getBlockState(at);
                helper.assertTrue(!HatDummyBlock.isDummy(state), "a Hard Point left with the released build");
                if (!state.isAir()) blocks++;
            }
            helper.assertTrue(blocks == 1, "the released build has " + blocks + " blocks");
            helper.assertTrue(shafted(level, mount(table, Bone.HARD_POINT)), "the table lost its shaft");
        }).thenExecuteAfter(3, () -> helper.assertTrue(!powered(level, mount(table, Bone.HARD_POINT)),
                "the fresh Hard Point kept the old signal")).thenSucceed();
    }

    private static BlockPos mount(BuildHostBlockEntity host, Bone bone) {
        BuildHostBlockEntity.Site site = host.sites().stream().filter(s -> s.bone() == bone).findFirst().orElseThrow();
        return BuildSites.dummyOrigin(BuildSites.live(site.hat()), bone, site.offset());
    }

    private static BlockPos worn(ItemStack stack, ServerPlayer player, Bone bone) {
        for (ServerSubLevel build : com.misterblusky9.suityourself.build.CarriedBuilds.worn(player)) {
            var stored = com.misterblusky9.suityourself.build.HatStorage.getOrLoad(player.serverLevel()).peek(Pieces.token(stack, bone));
            if (stored != null && build.getUniqueId().equals(stored.getUUID("uuid")))
                return BuildSites.dummyOrigin(build, bone, Pieces.offset(stack, bone));
        }
        throw new net.minecraft.gametest.framework.GameTestAssertException(bone + " is not worn live");
    }

    private static void click(ServerLevel level, ServerPlayer player, BlockPos at, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        player.gameMode.useItemOn(player, level, stack, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at), Direction.NORTH, at, false));
    }

    private static void pull(ServerLevel level, ServerPlayer player, BlockPos at) {
        click(level, player, at.above(), ItemStack.EMPTY);
    }

    private static boolean powered(ServerLevel level, BlockPos at) {
        return level.getBlockState(at).getValue(ShaftedHardPointBlock.POWERED);
    }

    private static boolean shafted(ServerLevel level, BlockPos at) {
        return ShaftedHardPointBlock.isShafted(level.getBlockState(at))
                && level.getBlockEntity(at) instanceof ShaftedHardPointBlockEntity;
    }

    private static float speed(ServerLevel level, BlockPos at) {
        return ((KineticBlockEntity) level.getBlockEntity(at)).getSpeed();
    }

    private static int air(ItemStack stack) {
        return stack.getOrDefault(AllDataComponents.BACKTANK_AIR, 0);
    }
}
