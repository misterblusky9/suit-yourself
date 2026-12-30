package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.HardPointPush;
import com.misterblusky9.suityourself.build.JetBurns;
import com.misterblusky9.suityourself.build.Pieces;
import dev.propulsionteam.propulsionsimulated.content.thruster.ThrusterDamager;
import dev.propulsionteam.propulsionsimulated.content.thruster.thruster.ThrusterBlockEntity;
import dev.propulsionteam.propulsionsimulated.utility.AbstractAreaDamagerBehaviour;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;
import com.misterblusky9.suityourself.item.ModItems;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.Method;
import java.util.Optional;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import java.util.Locale;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import static com.misterblusky9.suityourself.flight.Suit.Part.BLOCK;
import static com.misterblusky9.suityourself.flight.Suit.Part.FAN;
import static com.misterblusky9.suityourself.flight.Suit.Part.FUEL_THRUSTER;
import static com.misterblusky9.suityourself.flight.Suit.Part.PROPELLER;
import static com.misterblusky9.suityourself.flight.Suit.Part.SAIL;
import static com.misterblusky9.suityourself.flight.Suit.Part.SYMMETRIC_SAIL;
import static com.misterblusky9.suityourself.flight.Suit.Part.THRUSTER;
import static com.misterblusky9.suityourself.flight.Suit.mount;

@GameTestHolder("suityourself_flight")
@PrefixGameTestTemplate(false)
public final class FlightTests {
    private static final int RUN = 240;
    private static final int TIMEOUT = 400;

    static final Suit BARE = Suit.of("bare");
    static final Suit STONE = Suit.of("stone", mount(Bone.CHEST_BACK_CENTRE_2, BLOCK, 1));
    private static final int FANS_EACH = 64;
    private static final int SAILS_EACH = 256;
    private static final int PROPELLERS_EACH = 32;
    private static final int THRUSTER_COUNT = 8;

    static final Suit FANS = Suit.of("fans",
            mount(Bone.CHEST_BACK_RIGHT_UPPER, FAN, FANS_EACH), mount(Bone.CHEST_BACK_LEFT_UPPER, FAN, FANS_EACH));
    static final Suit SAILS = Suit.of("sails",
            mount(Bone.CHEST_BACK_RIGHT_LOWER, SAIL, SAILS_EACH), mount(Bone.CHEST_BACK_LEFT_LOWER, SAIL, SAILS_EACH));
    static final Suit FANS_SAILS = Suit.of("fans+sails",
            mount(Bone.CHEST_BACK_RIGHT_UPPER, FAN, FANS_EACH), mount(Bone.CHEST_BACK_LEFT_UPPER, FAN, FANS_EACH),
            mount(Bone.CHEST_BACK_RIGHT_LOWER, SAIL, SAILS_EACH), mount(Bone.CHEST_BACK_LEFT_LOWER, SAIL, SAILS_EACH));
    static final Suit SYMMETRIC = Suit.of("symmetric",
            mount(Bone.CHEST_BACK_RIGHT_LOWER, SYMMETRIC_SAIL, SAILS_EACH),
            mount(Bone.CHEST_BACK_LEFT_LOWER, SYMMETRIC_SAIL, SAILS_EACH));
    static final Suit FANS_SYMMETRIC = Suit.of("fans+symmetric",
            mount(Bone.CHEST_BACK_RIGHT_UPPER, FAN, FANS_EACH), mount(Bone.CHEST_BACK_LEFT_UPPER, FAN, FANS_EACH),
            mount(Bone.CHEST_BACK_RIGHT_LOWER, SYMMETRIC_SAIL, SAILS_EACH),
            mount(Bone.CHEST_BACK_LEFT_LOWER, SYMMETRIC_SAIL, SAILS_EACH));
    static final Suit PROPELLERS = Suit.of("props+symmetric",
            mount(Bone.CHEST_BACK_RIGHT_UPPER, PROPELLER, PROPELLERS_EACH),
            mount(Bone.CHEST_BACK_LEFT_UPPER, PROPELLER, PROPELLERS_EACH),
            mount(Bone.CHEST_BACK_RIGHT_LOWER, SYMMETRIC_SAIL, SAILS_EACH),
            mount(Bone.CHEST_BACK_LEFT_LOWER, SYMMETRIC_SAIL, SAILS_EACH));
    static final Suit THRUSTERS = Suit.of("thrusters", mount(Bone.CHEST_BACK_CENTRE_2, THRUSTER, THRUSTER_COUNT));

    private static FlightRig.Plan glide(String name) {
        return FlightRig.Plan.level(name, true, RUN);
    }

    private static FlightRig.Plan fall(String name) {
        return FlightRig.Plan.level(name, false, 80);
    }

    private static void stable(FlightResult result) {
        result.sane()
                .expect(result.pinned() < 10, "push sits on the MAX_CHANGE cap in steady flight")
                .expect(result.flips() < 20, "speed rings tick to tick in steady flight");
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_bare_glide")
    public static void bareHarnessOnlyFalls(GameTestHelper helper) {
        FlightRig.fly(helper, BARE, glide("bare_glide"), result -> result.sane()
                .expect(result.payloads() == 0, "a harness with no Hard Points sent a push")
                .expect(result.maxEnergyGain() < 1e-6, "a bare harness gained energy"));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_stone_glide")
    public static void deadWeightOnlyFalls(GameTestHelper helper) {
        FlightRig.fly(helper, STONE, glide("stone_glide"), result -> result.sane()
                .expect(result.maxEnergyGain() < 1e-4, "a stone on a Hard Point gained energy"));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_sails_fall")
    public static void sailsIndependentOfGlideFlag(GameTestHelper helper) {
        FlightRig.fly(helper, SAILS, fall("sails_fall"), result -> result.sane()
                .expect(result.maxInert() < 1e-4, "sail forces changed with the glide flag"));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_symmetric_fall")
    public static void symmetricSailsIndependentOfGlideFlag(GameTestHelper helper) {
        FlightRig.fly(helper, SYMMETRIC, fall("symmetric_fall"), result -> result.sane()
                .expect(result.maxInert() < 1e-4, "symmetric sail forces changed with the glide flag"));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_level")
    public static void fansFlyLevel(GameTestHelper helper) {
        FlightRig.fly(helper, FANS, glide("fans_level"), result -> {
            stable(result);
            result.expect(result.payloads() > 0, "fans sent no push")
                    .expect(result.earlyForward() > 0.0, "fans push backwards")
                    .expect(result.maxExternal() < 1e-6, "the wearer's own fans blew the wearer");
        });
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_lag")
    public static void fansFlyLevelWithLag(GameTestHelper helper) {
        FlightRig.fly(helper, FANS, glide("fans_level_lag3").delay(3), FlightTests::stable);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_climb")
    public static void fansClimb(GameTestHelper helper) {
        FlightRig.fly(helper, FANS, glide("fans_climb").pitch(-20.0), FlightResult::sane);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_dive")
    public static void fansDive(GameTestHelper helper) {
        FlightRig.fly(helper, FANS, glide("fans_dive").pitch(20.0), FlightResult::sane);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_fall")
    public static void fansStanding(GameTestHelper helper) {
        FlightRig.fly(helper, FANS, fall("fans_fall"), result -> result.sane()
                .expect(result.maxExternal() < 1e-6, "the wearer's own fans blew the wearer"));
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_sails_level")
    public static void fansAndSailsFlyLevel(GameTestHelper helper) {
        FlightRig.fly(helper, FANS_SAILS, glide("fans_sails_level"), FlightTests::stable);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_sails_climb")
    public static void fansAndSailsClimb(GameTestHelper helper) {
        FlightRig.fly(helper, FANS_SAILS, glide("fans_sails_climb").pitch(-20.0), FlightResult::sane);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_sails_glide")
    public static void sailsGlide(GameTestHelper helper) {
        FlightRig.fly(helper, SAILS, glide("sails_glide").launch(1.5).pitch(10.0), FlightResult::sane);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_symmetric_glide")
    public static void symmetricSailsGlide(GameTestHelper helper) {
        FlightRig.fly(helper, SYMMETRIC, glide("symmetric_glide").launch(1.5).pitch(10.0), FlightResult::sane);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_symmetric_level")
    public static void fansAndSymmetricSailsFlyLevel(GameTestHelper helper) {
        FlightRig.fly(helper, FANS_SYMMETRIC, glide("fans_symmetric_level"), FlightTests::stable);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_symmetric_climb")
    public static void fansAndSymmetricSailsClimb(GameTestHelper helper) {
        FlightRig.fly(helper, FANS_SYMMETRIC, glide("fans_symmetric_climb").pitch(-20.0), FlightResult::sane);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fans_symmetric_lag")
    public static void fansAndSymmetricSailsWithLag(GameTestHelper helper) {
        FlightRig.fly(helper, FANS_SYMMETRIC, glide("fans_symmetric_level_lag3").delay(3), FlightTests::stable);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_props_level")
    public static void propellersFlyLevel(GameTestHelper helper) {
        FlightRig.fly(helper, PROPELLERS, glide("props_level"), result -> {
            stable(result);
            result.expect(result.payloads() > 0, "propellers sent no push")
                    .expect(result.earlyForward() > 0.0, "propellers push backwards");
        });
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_props_climb")
    public static void propellersClimb(GameTestHelper helper) {
        FlightRig.fly(helper, PROPELLERS, glide("props_climb").pitch(-20.0), FlightResult::sane);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_thrusters_level")
    public static void thrustersFlyLevel(GameTestHelper helper) {
        FlightRig.fly(helper, THRUSTERS, glide("thrusters_level"), result -> {
            stable(result);
            result.expect(result.payloads() > 0, "thrusters sent no push")
                    .expect(result.earlyForward() > 0.0, "thrusters push backwards");
        });
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_thrusters_lag")
    public static void thrustersFlyLevelWithLag(GameTestHelper helper) {
        FlightRig.fly(helper, THRUSTERS, glide("thrusters_level_lag3").delay(3), FlightTests::stable);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_thrusters_climb")
    public static void thrustersClimb(GameTestHelper helper) {
        FlightRig.fly(helper, THRUSTERS, glide("thrusters_climb").pitch(-20.0), FlightResult::sane);
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_thrusters_hover")
    public static void thrustersStanding(GameTestHelper helper) {
        FlightRig.fly(helper, THRUSTERS, fall("thrusters_upright"), FlightResult::sane);
    }

    private static final int WINDOW = 20;

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_fuel_burn")
    public static void hardPointThrustersBurnFuelBySize(GameTestHelper helper) {
        Bone spot = Bone.CHEST_BACK_CENTRE_2;
        Suit suit = Suit.of("fuel", mount(spot, FUEL_THRUSTER, 1));
        BuildHostBlockEntity[] host = new BuildHostBlockEntity[1];
        ServerPlayer[] wearer = new ServerPlayer[1];
        ThrusterBlockEntity[] ground = new ThrusterBlockEntity[1];
        long[] when = new long[2];
        int[] fuel = new int[6];
        double[] factor = new double[3];
        helper.onEachTick(() -> {
            if (wearer[0] != null) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(wearer[0]));
        });
        helper.startSequence()
                .thenExecute(() -> host[0] = FlightRig.mannequin(helper, suit))
                .thenExecuteAfter(3, () -> {
                    suit.build(helper.getLevel(), host[0]);
                    ground[0] = Suit.fuelled(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)),
                            Direction.DOWN, Direction.EAST);
                })
                .thenExecuteAfter(20, () -> {
                    when[0] = helper.getLevel().getGameTime();
                    fuel[0] = Suit.refuel(ground[0]);
                    ThrusterBlockEntity stand = onStand(helper, host[0], spot);
                    factor[0] = HardPointPush.fuelFactor(stand.getLevel(), stand.getBlockPos());
                    factor[2] = HardPointPush.fuelFactor(ground[0].getLevel(), ground[0].getBlockPos());
                    fuel[2] = Suit.refuel(stand);
                })
                .thenExecuteAfter(WINDOW, () -> fuel[3] = amount(onStand(helper, host[0], spot)))
                .thenExecute(() -> {
                    ItemStack harness = host[0].items().extractItem(1, 1, false);
                    helper.assertTrue(!harness.isEmpty(), "no harness came off the mannequin");
                    wearer[0] = FlightRig.wearer(helper, harness, "fuel_burn");
                })
                .thenExecuteAfter(5, () -> {
                    ThrusterBlockEntity worn = worn(helper, wearer[0], spot);
                    factor[1] = HardPointPush.fuelFactor(worn.getLevel(), worn.getBlockPos());
                    fuel[4] = Suit.refuel(worn);
                })
                .thenExecuteAfter(WINDOW, () -> {
                    fuel[5] = amount(worn(helper, wearer[0], spot));
                    fuel[1] = amount(ground[0]);
                    when[1] = helper.getLevel().getGameTime();
                })
                .thenExecute(() -> {
                    double base = (fuel[0] - fuel[1]) / (double) (when[1] - when[0]);
                    double stand = (fuel[2] - fuel[3]) / (double) WINDOW;
                    double worn = (fuel[4] - fuel[5]) / (double) WINDOW;
                    FlightLog.summary(String.format(Locale.ROOT,
                            "fuel_burn                    factor ground x%.0f, mannequin x%.0f, worn x%.0f"
                                    + " | measured ground %.3f, mannequin %.3f, worn %.3f mB/tick",
                            factor[2], factor[0], factor[1], base, stand, worn));
                    helper.assertTrue(factor[2] == 1.0, "a thruster in the world burns x" + factor[2]);
                    helper.assertTrue(factor[0] == HardPointPush.HARD_POINT_FUEL, "a Hard Point thruster on the mannequin burns x" + factor[0]);
                    helper.assertTrue(factor[1] == HardPointPush.HARD_POINT_FUEL, "a worn Hard Point thruster burns x" + factor[1]);
                    helper.assertTrue(fuel[3] > 0 && fuel[5] > 0, "a Hard Point thruster ran dry inside the window");
                    helper.assertTrue(stand > 0.0 && worn > 0.0, "a Hard Point thruster burned no fuel");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_jet_burns")
    public static void hardPointJetsBurnOnlyExposedParts(GameTestHelper helper) {
        Bone spot = Bone.CHEST_BACK_CENTRE_2;
        Suit suit = Suit.of("jets", mount(spot, FUEL_THRUSTER, 1));
        BuildHostBlockEntity[] host = new BuildHostBlockEntity[1];
        ServerPlayer[] wearer = new ServerPlayer[1];
        ThrusterBlockEntity[] ground = new ThrusterBlockEntity[1];
        helper.onEachTick(() -> {
            if (wearer[0] != null) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(wearer[0]));
        });
        helper.startSequence()
                .thenExecute(() -> host[0] = FlightRig.mannequin(helper, suit))
                .thenExecuteAfter(3, () -> {
                    suit.build(helper.getLevel(), host[0]);
                    ground[0] = Suit.fuelled(helper.getLevel(), helper.absolutePos(new BlockPos(1, 1, 1)),
                            Direction.DOWN, Direction.EAST);
                })
                .thenExecuteAfter(20, () -> {
                    ItemStack harness = host[0].items().extractItem(1, 1, false);
                    helper.assertTrue(!harness.isEmpty(), "no harness came off the mannequin");
                    wearer[0] = FlightRig.wearer(helper, harness, "jet_burns");
                })
                .thenExecuteAfter(20, () -> {
                    ServerPlayer player = wearer[0];
                    ThrusterBlockEntity jet = worn(helper, player, spot);
                    Suit.refuel(jet);
                    AbstractAreaDamagerBehaviour.DamageZone big = zone(ground[0]);
                    AbstractAreaDamagerBehaviour.DamageZone small = zone(jet);
                    helper.assertTrue(big != null, "a full-throttle thruster in the world has no plume");
                    helper.assertTrue(small != null, "a full-throttle worn Hard Point thruster has no plume");
                    double ratio = small.dimensions().x / big.dimensions().x;
                    boolean own = JetBurns.burns(player, small.worldBox().center(), small.worldBox().direction(), small.dimensions());
                    FlightLog.summary(String.format(Locale.ROOT,
                            "jet_burns                    plume ground %.2f wide %.2f long | worn %.3f wide %.3f long (x%.4f)"
                                    + " | back jet burns its wearer: %s",
                            big.dimensions().x, big.dimensions().z, small.dimensions().x, small.dimensions().z, ratio, own));
                    helper.assertTrue(Math.abs(ratio - 1.0 / 16.0) < 1.0E-6, "worn plume width is x" + ratio + " of the world one");

                    Vec3 feet = player.position();
                    Vec3 up = new Vec3(0, 1, 0);
                    Vec3 puff = new Vec3(0.1, 0.1, 0.1);
                    Vec3 face = feet.add(0, 1.75, 0);
                    Vec3 belly = feet.add(0, 1.1, 0);
                    Vec3 shin = feet.add(0, 0.2, 0);
                    Vec3 beside = feet.add(1.0, 1.1, 0);
                    helper.assertTrue(JetBurns.burns(player, face, up, puff), "a jet to the bare face does not burn");
                    helper.assertTrue(JetBurns.burns(player, belly, up, puff), "a jet to the body does not burn");
                    helper.assertTrue(JetBurns.burns(player, shin, up, puff), "a jet to the bare shin does not burn");
                    helper.assertTrue(!JetBurns.burns(player, beside, up, puff), "a jet a block beside the wearer burns");
                    player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.NETHERITE_HELMET));
                    helper.assertTrue(!JetBurns.burns(player, face, up, puff), "a netherite helmet does not cover the face");
                    helper.assertTrue(JetBurns.burns(player, belly, up, puff), "a netherite helmet covers the body");
                    player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
                    helper.assertTrue(JetBurns.burns(player, face, up, puff), "a diamond helmet covers the face");
                    player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.NETHERITE_LEGGINGS));
                    helper.assertTrue(JetBurns.burns(player, shin, up, puff), "netherite leggings cover the shin");
                    player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.NETHERITE_BOOTS));
                    helper.assertTrue(!JetBurns.burns(player, shin, up, puff), "netherite boots do not cover the shin");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = TIMEOUT, batch = "flight_waist")
    public static void leggingsCarryAHardPointOnTheWaist(GameTestHelper helper) {
        Bone spot = Bone.WAIST_BACK;
        Suit empty = Suit.of("waist");
        BuildHostBlockEntity[] host = new BuildHostBlockEntity[1];
        ServerPlayer[] wearer = new ServerPlayer[1];
        ItemStack leggings = new ItemStack(Items.IRON_LEGGINGS);
        helper.assertTrue(Pieces.mount(leggings, spot, new ItemStack(ModItems.HARD_POINT.get())), "leggings refused the waist Hard Point");
        helper.assertTrue(!Pieces.mountable(new ItemStack(Items.IRON_CHESTPLATE), spot), "a chestplate takes the waist Hard Point");
        helper.onEachTick(() -> {
            if (wearer[0] != null) CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(wearer[0]));
        });
        helper.startSequence()
                .thenExecute(() -> {
                    host[0] = FlightRig.mannequin(helper, empty);
                    helper.assertTrue(host[0].site(37).bone() == Bone.RIGHT_SOLE && host[0].site(38).bone() == Bone.LEFT_SOLE
                            && host[0].site(39).bone() == Bone.HELMET_FRONT_CENTRE_TOP, "saved mannequin spots moved");
                    helper.assertTrue(host[0].sites().getLast().bone() == spot, "the waist spot is not last");
                    helper.assertTrue(host[0].items().insertItem(2, leggings, false).isEmpty(), "mannequin refused the leggings");
                })
                .thenExecuteAfter(5, () -> {
                    BuildHostBlockEntity.Site site = host[0].sites().getLast();
                    ServerSubLevel build = site.hat() == null ? null : BuildSites.live(site.hat());
                    helper.assertTrue(build != null, "no build opened on the waist");
                    helper.getLevel().setBlock(BuildSites.dummyOrigin(build, spot, site.offset()).above(), Blocks.STONE.defaultBlockState(), 3);
                })
                .thenExecuteAfter(5, () -> {
                    ItemStack off = host[0].items().extractItem(2, 1, false);
                    helper.assertTrue(Pieces.token(off, spot) != null, "the leggings came off without the waist build");
                    wearer[0] = FlightRig.wearer(helper, ItemStack.EMPTY, "waist");
                    wearer[0].setItemSlot(EquipmentSlot.LEGS, off);
                })
                .thenExecuteAfter(10, () -> helper.assertTrue(CarriedBuilds.worn(wearer[0]).size() == 1,
                        "worn waist builds: " + CarriedBuilds.worn(wearer[0]).size()))
                .thenSucceed();
    }

    private static AbstractAreaDamagerBehaviour.DamageZone zone(ThrusterBlockEntity thruster) {
        ThrusterDamager damager = thruster.getBehaviour(AbstractAreaDamagerBehaviour.TYPE) instanceof ThrusterDamager d ? d : null;
        if (damager == null) throw new GameTestAssertException("thruster has no plume damager");
        try {
            Method method = ThrusterDamager.class.getDeclaredMethod("calculateDamageZone");
            method.setAccessible(true);
            @SuppressWarnings("unchecked")
            Optional<AbstractAreaDamagerBehaviour.DamageZone> zone = (Optional<AbstractAreaDamagerBehaviour.DamageZone>) method.invoke(damager);
            return zone.orElse(null);
        } catch (ReflectiveOperationException e) {
            throw new GameTestAssertException("could not read the plume: " + e);
        }
    }

    private static int amount(ThrusterBlockEntity thruster) {
        return thruster.tank.getPrimaryHandler().getFluidAmount();
    }

    private static ThrusterBlockEntity onStand(GameTestHelper helper, BuildHostBlockEntity host, Bone spot) {
        for (BuildHostBlockEntity.Site site : host.sites()) {
            if (site.bone() != spot || site.hat() == null) continue;
            ServerSubLevel build = BuildSites.live(site.hat());
            ThrusterBlockEntity thruster = build == null ? null
                    : Suit.fuelledThruster(helper.getLevel(), build, spot, site.offset());
            if (thruster != null) return thruster;
        }
        throw new GameTestAssertException("no fuelled thruster on the mannequin at " + spot);
    }

    private static ThrusterBlockEntity worn(GameTestHelper helper, ServerPlayer wearer, Bone spot) {
        ItemStack harness = wearer.getItemBySlot(EquipmentSlot.CHEST);
        for (ServerSubLevel build : CarriedBuilds.worn(wearer)) {
            ThrusterBlockEntity thruster = Suit.fuelledThruster(helper.getLevel(), build, spot, Pieces.offset(harness, spot));
            if (thruster != null) return thruster;
        }
        throw new GameTestAssertException("no fuelled thruster among " + CarriedBuilds.worn(wearer).size() + " worn builds");
    }
}
