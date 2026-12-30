package com.misterblusky9.suityourself.flight;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.Pieces;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class BuildEmissionTests {
    private static final Bone SPOT = Bone.CHEST_BACK_CENTRE_2;
    private static final Suit HARNESS = Suit.of("emissions", Suit.mount(SPOT, Suit.Part.BLOCK, 1));
    private static final Direction OUT = Direction.SOUTH;

    @GameTest(template = "empty", timeoutTicks = 200, batch = "build_emissions")
    public static void whatABuildEmitsTakesItsSize(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BuildHostBlockEntity host = FlightRig.mannequin(helper, HARNESS);
        ServerPlayer[] wearer = new ServerPlayer[1];
        ItemEntity[] thrown = new ItemEntity[1];
        Vec3[] start = new Vec3[1];
        double[] size = new double[1];
        helper.onEachTick(() -> {
            if (wearer[0] != null) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(wearer[0]));
        });
        helper.startSequence().thenExecuteAfter(3, () -> {
            BlockPos dropper = base(host);
            level.setBlock(dropper, Blocks.DROPPER.defaultBlockState().setValue(DispenserBlock.FACING, OUT), 3);
            ((DispenserBlockEntity) level.getBlockEntity(dropper)).setItem(0, new ItemStack(Items.EMERALD));
            level.setBlock(dropper.above(), Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
        }).thenExecuteAfter(8, () -> {
            ServerSubLevel build = root(host);
            helper.assertTrue(Hosted.isRoot(build), "the build is hosted");
            size[0] = build.logicalPose().scale().x();
            helper.assertTrue(size[0] < 0.5D, "the build is small: " + size[0]);
            Vec3 at = build.logicalPose().transformPosition(Vec3.atCenterOf(base(host)));
            var dropped = level.getEntitiesOfClass(ItemEntity.class, new AABB(at, at).inflate(3.0D), item -> item.getItem().is(Items.EMERALD));
            helper.assertTrue(dropped.size() == 1, "the dropper threw one item: " + dropped.size());
            sized(helper, "dropped item", dropped.getFirst(), size[0]);
            double width = dropped.getFirst().getBoundingBox().getXsize();
            near(helper, "dropped item box", width, 0.25D * size[0]);

            Vec3 cell = Vec3.atCenterOf(base(host).relative(OUT, 2));
            Vec3 clear = Vec3.atCenterOf(base(host).relative(OUT, 26));
            thrown[0] = new ItemEntity(level, clear.x, clear.y, clear.z, new ItemStack(Items.DIAMOND), 0.2D, 0.0D, 0.0D);
            thrown[0].setNoGravity(true);
            level.addFreshEntity(thrown[0]);
            sized(helper, "thrown item", thrown[0], size[0]);
            start[0] = thrown[0].position();

            ExperienceOrb orb = new ExperienceOrb(level, cell.x, cell.y, cell.z, 5);
            level.addFreshEntity(orb);
            sized(helper, "experience", orb, size[0]);

            Arrow arrow = new Arrow(EntityType.ARROW, level);
            arrow.setPos(cell);
            level.addFreshEntity(arrow);
            sized(helper, "arrow", arrow, 1.0D);
            arrow.discard();
            orb.discard();

            ItemEntity loose = new ItemEntity(level, at.x, at.y + 1.0D, at.z, new ItemStack(Items.STICK));
            level.addFreshEntity(loose);
            sized(helper, "item dropped in the world", loose, 1.0D);
            loose.discard();
        }).thenExecuteAfter(4, () -> {
            double moved = thrown[0].position().distanceTo(start[0]);
            double wanted = 0.0D;
            for (int tick = 0; tick < thrown[0].tickCount; tick++) wanted += 0.2D * size[0] * Math.pow(0.98D, tick);
            near(helper, "throw distance", moved, wanted);
            sized(helper, "thrown item later", thrown[0], size[0]);
            thrown[0].discard();
            ItemStack harness = host.items().extractItem(1, 1, false);
            wearer[0] = FlightRig.wearer(helper, harness, "emitter");
        }).thenExecuteAfter(20, () -> {
            ServerSubLevel build = CarriedBuilds.worn(wearer[0]).getFirst();
            BlockPos at = BuildSites.dummyOrigin(build, SPOT, Pieces.offset(
                    wearer[0].getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST), SPOT)).relative(OUT);
            Vec3 cell = Vec3.atCenterOf(at.relative(OUT, 2));
            ItemEntity item = new ItemEntity(level, cell.x, cell.y, cell.z, new ItemStack(Items.DIAMOND));
            level.addFreshEntity(item);
            sized(helper, "worn build item", item, build.logicalPose().scale().x());
            helper.assertTrue(item.position().distanceTo(wearer[0].position()) < 4.0D, "it left at the wearer");
            item.discard();
            wearer[0].setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, ItemStack.EMPTY);
        }).thenExecuteAfter(3, () -> wearer[0] = null).thenSucceed();
    }

    private static BuildHostBlockEntity.Site site(BuildHostBlockEntity host) {
        return host.sites().stream().filter(site -> site.bone() == SPOT).findFirst().orElseThrow();
    }

    private static ServerSubLevel root(BuildHostBlockEntity host) {
        return BuildSites.live(site(host).hat());
    }

    private static BlockPos base(BuildHostBlockEntity host) {
        return BuildSites.dummyOrigin(root(host), SPOT, site(host).offset()).relative(OUT);
    }

    private static void sized(GameTestHelper helper, String what, Entity entity, double wanted) {
        near(helper, what, Pym.entities().scaleOf(entity), wanted);
    }

    private static void near(GameTestHelper helper, String what, double got, double wanted) {
        helper.assertTrue(Math.abs(got - wanted) < 1.0E-4D, what + " was " + got + ", expected " + wanted);
    }

    private BuildEmissionTests() {}
}
