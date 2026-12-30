package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.build.Bone;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.WearerRig;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.companion.math.Pose3d;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.Vec3i;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Quaterniond;
import org.joml.Vector3d;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class MannequinBlockEntity extends BuildHostBlockEntity {
    public static final int NONE = -1;
    public static final int HEAD = 0;
    public static final int RIGHT_ARM = 1;
    public static final int LEFT_ARM = 2;
    public static final int RIGHT_LEG = 3;
    public static final int LEFT_LEG = 4;
    public static final int TORSO = 5;
    public static final int LAST_POSED = TORSO;
    private static final int POSE_VALUES = (LAST_POSED + 1) * 2;
    private static final Map<Player, MannequinBlockEntity> TURNING = new WeakHashMap<>();
    private static final int TURN_INTERVAL = 4;
    private static final float SHOWN_RATE = 0.6F;
    private static final float DETENT = 15.0F;
    private static final float DETENT_CATCH = DETENT * 0.6F;
    private static final float TURN_SETTLE = 0.1F;
    private static final double TURN_RANGE = 32.0;
    private static final float PITCH_LIMIT = 60.0F;
    private static final Reach ARM_REACH = new Reach(180.0, 60.0, 180.0, 45.0);
    private static final Reach LEG_REACH = new Reach(90.0, 90.0, 45.0, 15.0);
    private static final Reach TORSO_REACH = new Reach(0.0, 105.0, 90.0, 90.0);
    private static final double POLE_REACH = Math.sin(Math.toRadians(DETENT));
    private static final double TOUCH = 1.0E-4;
    private static final Bone.Part[] PARTS = {Bone.Part.HEAD, Bone.Part.RIGHT_ARM, Bone.Part.LEFT_ARM,
            Bone.Part.RIGHT_LEG, Bone.Part.LEFT_LEG, Bone.Part.BODY};
    private static final AABB[] BOXES = {box(-4, -8, -4, 4, 0, 4), box(-3, -2, -2, 1, 10, 2),
            box(-1, -2, -2, 3, 10, 2), box(-2, 0, -2, 2, 12, 2), box(-2, 0, -2, 2, 12, 2), box(-4, 0, -2, 4, 12, 2)};
    private final float[] target = new float[POSE_VALUES];
    private final float[] shown = new float[POSE_VALUES];
    private final float[] last = new float[POSE_VALUES];
    private boolean loaded;
    private @Nullable Player turner;
    private int turned = NONE;

    public MannequinBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.MANNEQUIN.get(), pos, state);
    }

    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, ModBlockEntities.MANNEQUIN.get(),
                (mannequin, side) -> mannequin.items());
    }

    private static AABB box(double x0, double y0, double z0, double x1, double y1, double z1) {
        return new AABB(x0 / 16.0, y0 / 16.0, z0 / 16.0, x1 / 16.0, y1 / 16.0, z1 / 16.0);
    }

    public static int partOf(Bone bone) {
        return switch (bone.part()) {
            case HEAD -> HEAD;
            case RIGHT_ARM -> RIGHT_ARM;
            case LEFT_ARM -> LEFT_ARM;
            case RIGHT_LEG -> RIGHT_LEG;
            case LEFT_LEG -> LEFT_LEG;
            default -> NONE;
        };
    }

    private double facing() {
        return getBlockState().getValue(MannequinBlock.FACING).toYRot();
    }

    public float[] pose(float partialTick) {
        float[] pose = new float[POSE_VALUES];
        for (int i = 0; i < POSE_VALUES; i++)
            pose[i] = i % 2 == 0 ? Mth.rotLerp(partialTick, last[i], shown[i]) : Mth.lerp(partialTick, last[i], shown[i]);
        return pose;
    }

    private float[] values() {
        return level != null && level.isClientSide ? shown : target;
    }

    private WearerRig.State state(float[] pose, Vector3d feet) {
        return WearerRig.State.posed(feet, facing(), pose[0], pose[1], 1.0,
                new WearerRig.Limbs(pose[2], pose[3], pose[4], pose[5], pose[6], pose[7], pose[8], pose[9],
                        pose[10], pose[11]));
    }

    public Matrix4d root(float partialTick) {
        return WearerRig.root(state(pose(partialTick), new Vector3d(0.5, 0.0, 0.5)));
    }

    public WearerRig.State figure(float partialTick) {
        return state(level != null && level.isClientSide ? pose(partialTick) : target, worldFeet());
    }

    private Quaterniond tilt(float[] pose) {
        Vector3d turn = WearerRig.limbRotation(pose[TORSO * 2], pose[TORSO * 2 + 1], true);
        Quaterniond frame = new Quaterniond().rotateY(Math.toRadians(180.0 - facing())).rotateZ(Math.PI);
        return new Quaterniond(frame).rotateZ(turn.z).rotateY(turn.y).rotateX(turn.x).mul(frame.invert());
    }

    private Pose3d frame(Site site, float[] pose) {
        return WearerRig.frame(state(pose, new Vector3d(0.5, 0.0, 0.5)), site.bone(), null, new Vector3d(),
                BuildSites.SUIT_SCALE);
    }

    @Override
    public Vec3 siteCentre(Site site) {
        Vector3d position = frame(site, values()).position();
        return new Vec3(position.x, position.y, position.z);
    }

    @Override
    public Quaterniond siteOrientation(Site site) {
        return new Quaterniond(frame(site, values()).orientation());
    }

    @Override
    public Vec3 siteCentre(Site site, float partialTick) {
        Vector3d position = frame(site, pose(partialTick)).position();
        return new Vec3(position.x, position.y, position.z);
    }

    @Override
    public Quaterniond siteOrientation(Site site, float partialTick) {
        return new Quaterniond(frame(site, pose(partialTick)).orientation());
    }

    private Matrix4d part(int index, float[] pose, Vector3d feet) {
        return WearerRig.bone(state(pose, feet), PARTS[index], null);
    }

    private Vector3d worldFeet() {
        return new Vector3d(worldPosition.getX() + 0.5, worldPosition.getY(), worldPosition.getZ() + 0.5);
    }

    public @Nullable BlockHitResult clipFigure(Vec3 from, Vec3 to, BlockPos pos) {
        float[] pose = values();
        Vector3d feet = worldFeet();
        BlockHitResult best = null;
        double closest = Double.MAX_VALUE;
        for (int i = 0; i < PARTS.length; i++) {
            Matrix4d matrix = part(i, pose, feet);
            Matrix4d back = new Matrix4d(matrix).invert();
            Vector3d a = back.transformPosition(new Vector3d(from.x, from.y, from.z));
            Vector3d b = back.transformPosition(new Vector3d(to.x, to.y, to.z));
            BlockHitResult hit = AABB.clip(List.of(BOXES[i]), new Vec3(a.x, a.y, a.z), new Vec3(b.x, b.y, b.z),
                    BlockPos.ZERO);
            if (hit == null) continue;
            Vec3 local = hit.getLocation();
            Vector3d world = matrix.transformPosition(new Vector3d(local.x, local.y, local.z));
            double distance = from.distanceToSqr(world.x, world.y, world.z);
            if (distance >= closest) continue;
            closest = distance;
            Vec3i normal = hit.getDirection().getNormal();
            Vector3d facing = matrix.transformDirection(new Vector3d(normal.getX(), normal.getY(), normal.getZ()));
            best = new BlockHitResult(new Vec3(world.x, world.y, world.z),
                    Direction.getNearest(facing.x, facing.y, facing.z), pos, false);
        }
        return best;
    }

    public int partAt(Vec3 point) {
        float[] pose = values();
        Vector3d feet = worldFeet();
        for (int i = HEAD; i <= LAST_POSED; i++) {
            Vector3d local = part(i, pose, feet).invert().transformPosition(new Vector3d(point.x, point.y, point.z));
            if (BOXES[i].inflate(TOUCH).contains(local.x, local.y, local.z)) return i;
        }
        return NONE;
    }

    public @Nullable Bone.Part bodyPartAt(Vec3 point) {
        int part = partAt(point);
        return part == NONE ? null : PARTS[part];
    }

    public boolean dressedAt(Vec3 point) {
        int part = partAt(point);
        if (part == NONE) return false;
        for (Site site : sites())
            if (site.bone().part() == PARTS[part] && !site.stack().isEmpty()) return true;
        return false;
    }

    public static @Nullable MannequinBlockEntity turning(Player player) {
        MannequinBlockEntity mannequin = TURNING.get(player);
        if (mannequin == null || !mannequin.isRemoved()) return mannequin;
        TURNING.remove(player);
        return null;
    }

    public void startTurning(Player player, int part) {
        if (turner != null) TURNING.remove(turner);
        turner = player;
        turned = part;
        TURNING.put(player, this);
    }

    public void stopTurning() {
        if (turner != null) TURNING.remove(turner);
        turner = null;
        turned = NONE;
    }

    @Override
    protected void serverTick() {
        if (turner == null) return;
        if (turner.isRemoved() || turner.level() != level || !PoseTool.held(turner) || !aim()) stopTurning();
    }

    private boolean aim() {
        Vec2 aimed = aimed(turner, turned);
        if (aimed == null) return false;
        Vec2 current = current(turned);
        if (level.getGameTime() % TURN_INTERVAL != 0 || aimed.x == current.x && aimed.y == current.y) return true;
        target[turned * 2] = aimed.x;
        target[turned * 2 + 1] = aimed.y;
        sync();
        return true;
    }

    public Vec2 current(int part) {
        return new Vec2(target[part * 2], target[part * 2 + 1]);
    }

    public void drivePose(float[] angles, int mask) {
        boolean changed = false;
        for (int part = RIGHT_ARM; part <= TORSO; part++) {
            if ((mask & (1 << part)) == 0) continue;
            int i = part * 2;
            if (target[i] == angles[i] && target[i + 1] == angles[i + 1]) continue;
            target[i] = angles[i];
            target[i + 1] = angles[i + 1];
            changed = true;
        }
        if (changed) sync();
    }

    public @Nullable Vec2 aimed(Player player, int part) {
        if (part < HEAD || part > LAST_POSED) return null;
        Vec3 eye = player.getEyePosition();
        Vec3 ahead = eye.add(player.getViewVector(1.0F));
        SubLevel parent = Sable.HELPER.getContaining(level, worldPosition);
        if (parent != null) {
            eye = parent.logicalPose().transformPositionInverse(eye);
            ahead = parent.logicalPose().transformPositionInverse(ahead);
        }
        Vector3d pivot = part(part, target, worldFeet()).transformPosition(new Vector3d());
        Vec3 away = eye.subtract(pivot.x, pivot.y, pivot.z);
        if (away.lengthSqr() > TURN_RANGE * TURN_RANGE) return null;
        Vec3 look = ahead.subtract(eye).normalize();
        Vec3 toPlayer = away.normalize();
        Vec2 current = current(part);
        Quaterniond untilt = part == TORSO ? new Quaterniond() : tilt(target).invert();
        if (part == HEAD) return head(untilted(untilt, look.subtract(toPlayer.scale(2.0 * look.dot(toPlayer)))), current);
        Vec3 level = new Vec3(away.x, 0.0, away.z);
        Vec3 across = level.lengthSqr() > 1.0E-6 ? level.normalize() : toPlayer;
        Vec3 forward = untilted(untilt, look.subtract(across.scale(2.0 * look.dot(across))));
        if (part == TORSO) return limb(forward, current, true, TORSO_REACH);
        boolean leg = part == RIGHT_LEG || part == LEFT_LEG;
        return limb(forward, current, part == RIGHT_ARM || part == RIGHT_LEG, leg ? LEG_REACH : ARM_REACH);
    }

    private static Vec3 untilted(Quaterniond untilt, Vec3 direction) {
        Vector3d turned = untilt.transform(new Vector3d(direction.x, direction.y, direction.z));
        return new Vec3(turned.x, turned.y, turned.z);
    }

    private Vec2 head(Vec3 forward, Vec2 current) {
        float yaw = (float) (Math.toDegrees(Mth.atan2(forward.z, forward.x)) - 90.0 - facing());
        float steepness = (float) -Math.toDegrees(Mth.atan2(forward.y, forward.horizontalDistance()));
        float pitch = Mth.clamp(steepness, -PITCH_LIMIT, PITCH_LIMIT);
        float yawGap = Mth.wrapDegrees(yaw - current.x);
        boolean turnYaw = Math.abs(yawGap) > DETENT_CATCH && Math.abs(steepness) < PITCH_LIMIT;
        boolean turnPitch = Math.abs(pitch - current.y) > DETENT_CATCH;
        return new Vec2(turnYaw ? Mth.wrapDegrees(Math.round((current.x + yawGap) / DETENT) * DETENT) : current.x,
                turnPitch ? Math.round(pitch / DETENT) * DETENT : current.y);
    }

    private Vec2 limb(Vec3 forward, Vec2 current, boolean right, Reach reach) {
        Vector3d model = new Quaterniond().rotateY(Math.toRadians(180.0 - facing())).invert()
                .transform(new Vector3d(forward.x, forward.y, forward.z));
        model.set(right ? -model.x : model.x, -model.y, model.z).normalize();
        double tilt = Math.toDegrees(Math.acos(Mth.clamp(model.y, -1.0, 1.0)));
        boolean overhead = model.y < 0.0 && Math.hypot(model.x, model.z) < POLE_REACH
                && Math.hypot(current.x, current.y) > 0.0;
        double heading = overhead ? heading(current.x, current.y) : Math.atan2(-model.x, -model.z);
        double limit = reach.at(heading);
        if (tilt > limit) {
            double flipped = heading + Math.PI;
            double other = reach.at(flipped);
            if (pointing(limit, heading).dot(model) >= pointing(other, flipped).dot(model)) {
                tilt = limit;
            } else {
                tilt = other;
                heading = flipped;
            }
        }
        double swing = -tilt * Math.cos(heading);
        double raise = tilt * Math.sin(heading);
        double snappedSwing = Math.abs(swing - current.x) > DETENT_CATCH ? Math.round(swing / DETENT) * DETENT : current.x;
        double snappedRaise = Math.abs(raise - current.y) > DETENT_CATCH ? Math.round(raise / DETENT) * DETENT : current.y;
        if (reach.holds(snappedSwing, snappedRaise)) return new Vec2((float) snappedSwing, (float) snappedRaise);
        double best = Double.MAX_VALUE;
        Vec2 chosen = new Vec2(Math.round(swing), Math.round(raise));
        for (double a : new double[] {Math.floor(swing / DETENT) * DETENT, Math.ceil(swing / DETENT) * DETENT}) {
            for (double r : new double[] {Math.floor(raise / DETENT) * DETENT, Math.ceil(raise / DETENT) * DETENT}) {
                double gap = Math.hypot(a - swing, r - raise);
                if (gap >= best || !reach.holds(a, r)) continue;
                best = gap;
                chosen = new Vec2((float) a, (float) r);
            }
        }
        return chosen;
    }

    private static double heading(double swing, double raise) {
        return Math.atan2(raise, -swing);
    }

    private static Vector3d pointing(double tilt, double heading) {
        double t = Math.toRadians(tilt);
        return new Vector3d(-Math.sin(t) * Math.sin(heading), Math.cos(t), -Math.sin(t) * Math.cos(heading));
    }

    private record Reach(double forward, double back, double out, double in) {
        double at(double heading) {
            double along = Math.cos(heading);
            double across = Math.sin(heading);
            return Math.min((along >= 0.0 ? forward : back) * along * along + (across >= 0.0 ? out : in) * across * across,
                    180.0);
        }

        boolean holds(double swing, double raise) {
            double tilt = Math.hypot(swing, raise);
            return tilt == 0.0 || tilt <= at(heading(swing, raise)) + 1.0E-4;
        }
    }

    @Override
    protected void animate() {
        System.arraycopy(shown, 0, last, 0, POSE_VALUES);
        for (int i = 0; i < POSE_VALUES; i++) {
            boolean angle = i % 2 == 0;
            float gap = angle ? Mth.wrapDegrees(target[i] - shown[i]) : target[i] - shown[i];
            shown[i] += Math.abs(gap) < TURN_SETTLE ? gap : gap * SHOWN_RATE;
            if (!angle) continue;
            float turns = shown[i] - Mth.wrapDegrees(shown[i]);
            shown[i] -= turns;
            last[i] -= turns;
        }
    }

    @Override
    protected void write(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.write(tag, registries, clientPacket);
        int[] pose = new int[POSE_VALUES];
        boolean posed = false;
        for (int i = 0; i < POSE_VALUES; i++) {
            pose[i] = Math.round(target[i]);
            posed |= pose[i] != 0;
        }
        if (posed || clientPacket) tag.putIntArray("Pose", pose);
    }

    @Override
    protected void read(CompoundTag tag, HolderLookup.Provider registries, boolean clientPacket) {
        super.read(tag, registries, clientPacket);
        int[] pose = tag.getIntArray("Pose");
        boolean known = pose.length <= POSE_VALUES && pose.length % 2 == 0;
        for (int i = 0; i < POSE_VALUES; i++) target[i] = known && i < pose.length ? pose[i] : 0.0F;
        if (loaded && clientPacket) return;
        loaded = true;
        System.arraycopy(target, 0, shown, 0, POSE_VALUES);
        System.arraycopy(target, 0, last, 0, POSE_VALUES);
    }
}
