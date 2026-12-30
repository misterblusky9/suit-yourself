package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.PlayerLimbPoses;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec2;
import org.jetbrains.annotations.Nullable;

import java.util.HashSet;
import java.util.Set;

import static net.minecraft.world.level.block.state.properties.BlockStateProperties.POWERED;

public class PoseDriverBlockEntity extends BlockEntity {
    private static final int SIZE = (MannequinBlockEntity.TORSO + 1) * 2;
    private static final int VALID_MASK = ((1 << (MannequinBlockEntity.TORSO + 1)) - 1) & ~1;
    private final float[] stored = new float[SIZE];
    private int mask;
    private int transitionTicks = 8;
    private float influence;
    public int transitionTicks() { return transitionTicks; }
    public void cycleTransition() {
        transitionTicks = switch (transitionTicks) { case 0 -> 4; case 4 -> 8; case 8 -> 12; case 12 -> 20; default -> 0; };
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }
    private PlayerLimbPoses.TorsoFrame torsoFrame = PlayerLimbPoses.TorsoFrame.GRAVITY;

    public PlayerLimbPoses.TorsoFrame torsoFrame() { return torsoFrame; }

    public void cycleTorsoFrame() {
        torsoFrame = torsoFrame.next();
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    public PoseDriverBlockEntity(BlockPos pos, BlockState state) {
        super(SuitControllers.POSE_DRIVER_ENTITY.get(), pos, state);
    }

    public boolean hasPose(int part) {
        return part >= MannequinBlockEntity.RIGHT_ARM && part <= MannequinBlockEntity.TORSO && (mask & (1 << part)) != 0;
    }

    public @Nullable MannequinBlockEntity mannequin() {
        if (level == null || !(Sable.HELPER.getContaining(level, worldPosition) instanceof ServerSubLevel at)) return null;
        Set<ServerSubLevel> seen = new HashSet<>();
        while (at != null && seen.add(at)) {
            if (BuildSites.hostOf(at) instanceof MannequinBlockEntity mannequin) return mannequin;
            ServerSubLevel root = Hosted.rootOf(at);
            at = root != null && root != at ? root : Detached.parent(at);
        }
        return null;
    }

    public void toggle(int part, MannequinBlockEntity mannequin) {
        if (part < MannequinBlockEntity.RIGHT_ARM || part > MannequinBlockEntity.TORSO) return;
        if (hasPose(part)) {
            mask &= ~(1 << part);
            stored[part * 2] = stored[part * 2 + 1] = 0;
        } else {
            Vec2 pose = mannequin.current(part);
            stored[part * 2] = pose.x;
            stored[part * 2 + 1] = pose.y;
            mask |= 1 << part;
        }
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    static void tick(Level level, BlockPos pos, BlockState state, PoseDriverBlockEntity driver) {
        int signal = level.getBestNeighborSignal(pos);
        boolean wasPowered = state.getValue(POWERED);
        boolean powered = signal > 0;
        if (powered != wasPowered) level.setBlock(pos, state.setValue(POWERED, powered), Block.UPDATE_CLIENTS);
        float previous = driver.influence;
        driver.influence = com.misterblusky9.suityourself.build.SuitDynamics.ramp(previous,
                Mth.clamp(signal, 0, 15) / 15.0F, driver.transitionTicks);
        var wearer = CarriedBuilds.wearer(level, pos);
        if (wearer != null) {
            int wornMask = driver.mask;
            if (!driver.torsoFrame.requiresRecording()) wornMask |= 1 << MannequinBlockEntity.TORSO;
            if (driver.influence > 0 && wornMask != 0)
                PlayerLimbPoses.submit(wearer, pos, wornMask, driver.stored, driver.influence, driver.torsoFrame);
            return;
        }
        if ((!powered && !wasPowered && previous == 0) || driver.mask == 0) return;
        MannequinBlockEntity mannequin = driver.mannequin();
        if (mannequin == null) return;
        float blend = driver.influence;
        float[] angles = new float[SIZE];
        for (int i = 0; i < SIZE; i++) angles[i] = driver.stored[i] * blend;
        mannequin.drivePose(angles, driver.mask);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putInt("PoseMask", mask);
        tag.putInt("TransitionTicks", transitionTicks);
        tag.putString("TorsoFrame", torsoFrame.name());
        int[] bits = new int[SIZE];
        for (int i = 0; i < SIZE; i++) bits[i] = Float.floatToIntBits(stored[i]);
        tag.putIntArray("StoredPose", bits);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        torsoFrame = PlayerLimbPoses.TorsoFrame.load(tag.getString("TorsoFrame"));
        transitionTicks = tag.contains("TransitionTicks") ? Mth.clamp(tag.getInt("TransitionTicks"), 0, 20) : 8;
        int[] bits = tag.getIntArray("StoredPose");
        mask = bits.length == SIZE ? tag.getInt("PoseMask") & VALID_MASK : 0;
        for (int i = 0; i < SIZE; i++) stored[i] = mask == 0 ? 0 : Float.intBitsToFloat(bits[i]);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        saveAdditional(tag, registries);
        return tag;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
