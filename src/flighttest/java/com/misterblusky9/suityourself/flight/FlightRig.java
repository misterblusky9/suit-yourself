package com.misterblusky9.suityourself.flight;

import com.misterblusky9.suityourself.block.MannequinBlock;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.BodyPoses;
import com.misterblusky9.suityourself.build.SuitDynamics;
import com.misterblusky9.suityourself.network.HardPointPushPayload;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3d;

import java.lang.reflect.Field;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.IntToDoubleFunction;

public final class FlightRig {
    public static final double ALTITUDE = 260.0;
    private static final Field FALL_FLY_TICKS = fallFlyTicks();

    public record Plan(String name, boolean glide, int delay, double launch, int warmup, int ticks,
                       IntToDoubleFunction pitch) {
        public static Plan level(String name, boolean glide, int ticks) {
            return new Plan(name, glide, 1, glide ? 1.0 : 0.0, 40, ticks, t -> 0.0);
        }

        public Plan delay(int delay) {
            return new Plan(name, glide, delay, launch, warmup, ticks, pitch);
        }

        public Plan launch(double launch) {
            return new Plan(name, glide, delay, launch, warmup, ticks, pitch);
        }

        public Plan pitch(double degrees) {
            return new Plan(name, glide, delay, launch, warmup, ticks, t -> degrees);
        }

        public Plan pitch(IntToDoubleFunction pitch) {
            return new Plan(name, glide, delay, launch, warmup, ticks, pitch);
        }

        public int timeout() {
            return 20 + warmup + ticks + 20;
        }
    }

    public record Sample(int tick, double x, double y, double z, double vx, double vy, double vz, double speed,
                         double pitch, boolean payload, double change, double external, boolean gliding,
                         double forward, double inert) {}

    private final GameTestHelper helper;
    private final Suit suit;
    private final Plan plan;
    private final List<Sample> samples = new ArrayList<>();
    private final ArrayDeque<Optional<HardPointPushPayload>> queue = new ArrayDeque<>();
    private BuildHostBlockEntity mannequin;
    private @Nullable ServerPlayer player;
    private @Nullable Capture capture;
    private Vec3 lastEnd = Vec3.ZERO;
    private int tick;
    private int landed = -1;
    private boolean finished;

    private FlightRig(GameTestHelper helper, Suit suit, Plan plan) {
        this.helper = helper;
        this.suit = suit;
        this.plan = plan;
    }

    public static void fly(GameTestHelper helper, Suit suit, Plan plan, Consumer<FlightResult> checks) {
        FlightRig rig = new FlightRig(helper, suit, plan);
        helper.onEachTick(rig::tick);
        helper.startSequence()
                .thenExecute(rig::stage)
                .thenExecuteAfter(3, rig::build)
                .thenExecuteAfter(3, rig::wear)
                .thenWaitUntil(() -> {
                    if (!rig.finished) throw new GameTestAssertException("still flying");
                })
                .thenExecute(() -> {
                    FlightResult result = new FlightResult(suit, plan, List.copyOf(rig.samples), rig.landed);
                    FlightLog.csv(plan.name(), result.samples());
                    FlightLog.summary(result.describe());
                    checks.accept(result);
                })
                .thenSucceed();
    }

    private void stage() {
        mannequin = mannequin(helper, suit);
    }

    public static BuildHostBlockEntity mannequin(GameTestHelper helper, Suit suit) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) helper.setBlock(x, 0, z, Blocks.STONE);
        BlockPos at = new BlockPos(4, 1, 4);
        BlockState lower = ModBlocks.MANNEQUIN.get().defaultBlockState().setValue(MannequinBlock.FACING, Direction.SOUTH);
        helper.setBlock(at, lower);
        helper.setBlock(at.above(), lower.setValue(MannequinBlock.HALF, DoubleBlockHalf.UPPER));
        BuildHostBlockEntity host = helper.getBlockEntity(at);
        helper.assertTrue(host.items().insertItem(1, suit.harness(), false).isEmpty(),
                "mannequin refused the Flight Harness");
        return host;
    }

    public static ServerPlayer wearer(GameTestHelper helper, ItemStack harness, String name) {
        ServerLevel level = helper.getLevel();
        ServerPlayer wearer = new FakePlayer(level, new GameProfile(UUID.randomUUID(), name));
        wearer.connection = new Capture(level.getServer(), wearer);
        Vec3 start = helper.absoluteVec(new Vec3(4.5, 0.0, 4.5));
        wearer.moveTo(start.x, ALTITUDE, start.z, 0.0F, 0.0F);
        wearer.setYHeadRot(0.0F);
        wearer.yHeadRotO = 0.0F;
        wearer.yBodyRot = 0.0F;
        wearer.yBodyRotO = 0.0F;
        wearer.setItemSlot(EquipmentSlot.CHEST, harness);
        return wearer;
    }

    private void build() {
        suit.build(helper.getLevel(), mannequin);
    }

    private void wear() {
        ItemStack harness = mannequin.items().extractItem(1, 1, false);
        helper.assertTrue(!harness.isEmpty(), "no harness came off the mannequin");
        ServerPlayer wearer = wearer(helper, harness, "flight_" + plan.name());
        capture = (Capture) wearer.connection;
        if (plan.glide()) {
            wearer.startFallFlying();
            wearer.setPose(Pose.FALL_FLYING);
        }
        player = wearer;
    }

    private void tick() {
        ServerPlayer wearer = player;
        if (wearer == null || finished) return;
        double external = wearer.getDeltaMovement().subtract(lastEnd).length();
        capture.last = null;
        CarriedBuilds.onPlayerTick(new PlayerTickEvent.Post(wearer));
        queue.addLast(Optional.ofNullable(capture.last));
        tick++;
        double pitch = plan.pitch().applyAsDouble(Math.max(0, tick - plan.warmup()));
        aim(wearer, pitch);
        if (plan.glide()) BodyPoses.set(wearer, BodyPoses.upright(0).rotateX(Math.toRadians(90 + pitch)));
        if (tick <= plan.warmup()) {
            if (plan.glide()) spendGlideTick(wearer);
            wearer.setDeltaMovement(Vec3.ZERO);
            lastEnd = Vec3.ZERO;
            if (tick == plan.warmup()) {
                queue.clear();
                lastEnd = wearer.getLookAngle().scale(plan.launch());
                wearer.setDeltaMovement(lastEnd);
            }
            return;
        }
        HardPointPushPayload payload = null;
        if (queue.size() > plan.delay()) payload = queue.pollFirst().orElse(null);
        Vec3 motion = wearer.getDeltaMovement();
        Vector3d before = new Vector3d(motion.x, motion.y, motion.z);
        Vector3d after = before;
        double forward = 0.0;
        double inert = 0.0;
        if (payload != null && payload.finite()) {
            boolean aero = SuitDynamics.aeroActive(wearer);
            after = payload.applyForces(before, aero, null);
            Vec3 look = wearer.getLookAngle();
            forward = new Vector3d(after).sub(before).dot(look.x, look.y, look.z);
            inert = payload.apply(before, !wearer.isFallFlying(), aero, null).sub(after).length();
        }
        double change = new Vector3d(after).sub(before).length();
        wearer.setDeltaMovement(after.x, after.y, after.z);
        wearer.travel(Vec3.ZERO);
        if (wearer.isFallFlying()) spendGlideTick(wearer);
        lastEnd = wearer.getDeltaMovement();
        Vec3 v = lastEnd;
        samples.add(new Sample(tick - plan.warmup(), wearer.getX(), wearer.getY(), wearer.getZ(), v.x, v.y, v.z,
                v.length(), pitch, payload != null, change, external, wearer.isFallFlying(), forward, inert));
        if (landed < 0 && wearer.onGround()) landed = tick - plan.warmup();
        if (tick - plan.warmup() >= plan.ticks() || landed >= 0 || !Double.isFinite(wearer.getY())) finished = true;
    }

    private static void aim(ServerPlayer wearer, double pitch) {
        wearer.setXRot((float) pitch);
        wearer.xRotO = (float) pitch;
        wearer.setYRot(0.0F);
        wearer.yRotO = 0.0F;
        wearer.yBodyRot = 0.0F;
        wearer.yBodyRotO = 0.0F;
        wearer.setYHeadRot(0.0F);
        wearer.yHeadRotO = 0.0F;
    }

    private static void spendGlideTick(LivingEntity wearer) {
        try {
            FALL_FLY_TICKS.setInt(wearer, FALL_FLY_TICKS.getInt(wearer) + 1);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Field fallFlyTicks() {
        try {
            Field field = LivingEntity.class.getDeclaredField("fallFlyTicks");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    static final class Capture extends ServerGamePacketListenerImpl {
        @Nullable HardPointPushPayload last;
        final java.util.Map<String, Integer> sent = new java.util.TreeMap<>();

        Capture(MinecraftServer server, ServerPlayer player) {
            super(server, new Silent(), player, CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        @Override
        public void tick() {}

        @Override
        public void send(Packet<?> packet) {
            grab(packet);
        }

        @Override
        public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
            grab(packet);
        }

        private void grab(Packet<?> packet) {
            if (!(packet instanceof ClientboundBundlePacket)) sent.merge(packet instanceof ClientboundCustomPayloadPacket c
                    ? c.payload().getClass().getSimpleName() : packet.getClass().getSimpleName(), 1, Integer::sum);
            if (packet instanceof ClientboundCustomPayloadPacket custom
                    && custom.payload() instanceof HardPointPushPayload push) last = push;
            else if (packet instanceof ClientboundBundlePacket bundle)
                for (Packet<?> part : bundle.subPackets()) grab(part);
        }
    }

    private static final class Silent extends Connection {
        Silent() {
            super(PacketFlow.SERVERBOUND);
        }

        @Override
        public void setListenerForServerboundHandshake(PacketListener listener) {}
    }
}
