package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.pym.api.Detached;
import com.misterblusky9.suityourself.compat.create.mixin.LinearActuatorAccessor;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.AssemblyException;
import com.simibubi.create.content.contraptions.bearing.BearingBlock;
import com.simibubi.create.content.contraptions.bearing.ClockworkBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.MechanicalBearingBlockEntity;
import com.simibubi.create.content.contraptions.bearing.WindmillBearingBlockEntity;
import com.simibubi.create.content.contraptions.gantry.GantryCarriageBlock;
import com.simibubi.create.content.contraptions.gantry.GantryCarriageBlockEntity;
import com.simibubi.create.content.contraptions.gantry.GantryContraptionEntity;
import com.simibubi.create.content.contraptions.piston.LinearActuatorBlockEntity;
import com.simibubi.create.content.contraptions.pulley.PulleyBlockEntity;
import com.simibubi.create.content.kinetics.gantry.GantryShaftBlock;
import com.simibubi.create.content.kinetics.gantry.GantryShaftBlockEntity;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class HatContraptions {
    private static final String ASSEMBLED = "suityourself_assembled";
    private static final Set<UUID> OPENING = new HashSet<>();
    private static boolean restoring;

    public static boolean restoring() {
        return restoring;
    }

    public static void opened(ServerSubLevel build) {
        OPENING.add(build.getUniqueId());
    }

    public static void settled(ServerSubLevel root, List<ServerSubLevel> parts) {
        OPENING.remove(root.getUniqueId());
        for (ServerSubLevel part : parts)
            for (BlockEntity controller : controllers(part)) mark(controller, false);
    }

    public static void forgetRecord(ServerSubLevel build) {
        for (BlockEntity controller : controllers(build)) controller.getPersistentData().remove(ASSEMBLED);
    }

    public static void disassemble(ServerSubLevel hat) {
        if (hat == null || hat.isRemoved() || hat.getPlot() == null) return;
        ServerLevel level = hat.getLevel();
        ServerSubLevel parent = Detached.parent(hat);
        boolean opening = OPENING.contains(hat.getUniqueId()) || parent != null && OPENING.contains(parent.getUniqueId());
        List<BlockEntity> controllers = controllers(hat);
        Set<BlockPos> assembled = new HashSet<>();
        for (BlockEntity controller : controllers)
            if (running(controller) || opening && marked(controller)) assembled.add(controller.getBlockPos());
        for (BlockEntity controller : controllers) {
            if (controller.isRemoved()) continue;
            if (controller instanceof MechanicalBearingBlockEntity bearing) bearing.disassemble();
            else if (controller instanceof ClockworkBearingBlockEntity clockwork) clockwork.disassemble();
            else if (controller instanceof LinearActuatorBlockEntity actuator) actuator.disassemble();
        }
        AABB area = null;
        for (PlotChunkHolder holder : hat.getPlot().getLoadedChunks()) {
            ChunkPos pos = holder.getChunk().getPos();
            AABB column = new AABB(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(),
                    pos.getMaxBlockX() + 1, level.getMaxBuildHeight(), pos.getMaxBlockZ() + 1);
            area = area == null ? column : area.minmax(column);
        }
        if (area == null) return;
        for (AbstractContraptionEntity contraption : level.getEntities(
                EntityTypeTest.forClass(AbstractContraptionEntity.class), area,
                entity -> entity.isAlive() && entity.getVehicle() == null
                        && Sable.HELPER.getContaining(entity) == hat)) {
            if (contraption instanceof GantryContraptionEntity)
                assembled.add(BlockPos.containing(contraption.getAnchorVec().add(0.5D, 0.5D, 0.5D)));
            contraption.disassemble();
        }
        for (BlockEntity controller : controllers(hat)) mark(controller, assembled.contains(controller.getBlockPos()));
    }

    static boolean loaded(List<ServerSubLevel> parts) {
        for (ServerSubLevel part : parts)
            for (PlotChunkHolder holder : part.getPlot().getLoadedChunks())
                if (!part.getLevel().areEntitiesLoaded(holder.getChunk().getPos().toLong())) return false;
        return true;
    }

    static void resume(ServerSubLevel root, List<ServerSubLevel> parts, boolean first) {
        boolean opening = OPENING.contains(root.getUniqueId());
        List<LinearActuatorBlockEntity> still = new ArrayList<>();
        for (ServerSubLevel part : parts) {
            for (BlockEntity controller : controllers(part)) {
                if (controller.isRemoved()) continue;
                boolean unknown = opening && !controller.getPersistentData().contains(ASSEMBLED, Tag.TAG_BYTE);
                boolean due = opening && marked(controller);
                if (controller instanceof MechanicalBearingBlockEntity bearing) {
                    if (bearing.getMovedContraption() == null && (due || unknown || bearing.isRunning()))
                        resume(bearing, due);
                    if (due && bearing.getMovedContraption() != null) mark(bearing, false);
                } else if (controller instanceof LinearActuatorBlockEntity actuator) {
                    if (actuator.movedContraption != null || due && actuator.running) {
                        if (due) mark(actuator, false);
                    } else if (actuator.getSpeed() != 0 && (first || !due) && (due || unknown || actuator.running)) {
                        actuator.running = false;
                        actuator.assembleNextTick = true;
                    } else if (due) {
                        still.add(actuator);
                    }
                } else if (due && controller instanceof ClockworkBearingBlockEntity clockwork) {
                    if (!clockwork.isRunning()) clockwork.assemble();
                    if (clockwork.isRunning()) mark(clockwork, false);
                } else if (due && controller instanceof GantryCarriageBlockEntity carriage && drivable(carriage)) {
                    mark(carriage, false);
                    carriage.queueAssembly();
                }
            }
        }
        for (LinearActuatorBlockEntity actuator : still) {
            restore(actuator);
            if (actuator.running) mark(actuator, false);
        }
    }

    private static void resume(MechanicalBearingBlockEntity bearing, boolean due) {
        BlockState state = bearing.getBlockState();
        if (!(state.getBlock() instanceof BearingBlock)) return;
        BlockPos ahead = bearing.getBlockPos().relative(state.getValue(BearingBlock.FACING));
        if (bearing.getLevel().getBlockState(ahead).isAir()) return;
        if (!due && !(bearing instanceof WindmillBearingBlockEntity) && bearing.getSpeed() == 0) return;
        if (bearing.isRunning()) bearing.disassemble();
        bearing.assemble();
    }

    private static void restore(LinearActuatorBlockEntity actuator) {
        float speed = actuator.getTheoreticalSpeed();
        restoring = true;
        try {
            if (actuator instanceof PulleyBlockEntity)
                actuator.setSpeed(actuator.getLevel().getBlockState(actuator.getBlockPos().below()).isAir() ? 1.0F : -1.0F);
            ((LinearActuatorAccessor) actuator).suityourself$assemble();
        } catch (AssemblyException ignored) {
        } finally {
            actuator.setSpeed(speed);
            restoring = false;
        }
    }

    private static boolean drivable(GantryCarriageBlockEntity carriage) {
        BlockState state = carriage.getBlockState();
        if (!(state.getBlock() instanceof GantryCarriageBlock)) return false;
        Direction back = state.getValue(GantryCarriageBlock.FACING).getOpposite();
        return carriage.getLevel().getBlockEntity(carriage.getBlockPos().relative(back)) instanceof GantryShaftBlockEntity shaft
                && shaft.getBlockState().hasProperty(GantryShaftBlock.POWERED)
                && !shaft.getBlockState().getValue(GantryShaftBlock.POWERED) && shaft.canAssembleOn();
    }

    private static List<BlockEntity> controllers(ServerSubLevel build) {
        List<BlockEntity> controllers = new ArrayList<>();
        for (PlotChunkHolder holder : build.getPlot().getLoadedChunks()) {
            for (BlockEntity blockEntity : holder.getChunk().getBlockEntities().values()) {
                if (blockEntity instanceof MechanicalBearingBlockEntity || blockEntity instanceof ClockworkBearingBlockEntity
                        || blockEntity instanceof LinearActuatorBlockEntity || blockEntity instanceof GantryCarriageBlockEntity)
                    controllers.add(blockEntity);
            }
        }
        return controllers;
    }

    private static boolean running(BlockEntity controller) {
        return controller instanceof MechanicalBearingBlockEntity bearing && bearing.isRunning()
                || controller instanceof ClockworkBearingBlockEntity clockwork && clockwork.isRunning()
                || controller instanceof LinearActuatorBlockEntity actuator && actuator.running;
    }

    private static boolean marked(BlockEntity controller) {
        return controller.getPersistentData().getBoolean(ASSEMBLED);
    }

    private static void mark(BlockEntity controller, boolean assembled) {
        controller.getPersistentData().putBoolean(ASSEMBLED, assembled);
        controller.setChanged();
    }

    private HatContraptions() {}
}
