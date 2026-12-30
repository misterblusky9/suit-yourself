package com.misterblusky9.suityourself.compat.createbigcannons;

import com.misterblusky9.suityourself.api.SuitExtension;
import com.misterblusky9.suityourself.api.SuitYourselfApi;
import dev.ryanhcode.sable.Sable;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.plot.PlotChunkHolder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.entity.EntityTypeTest;
import net.minecraft.world.phys.AABB;
import rbasamoyai.createbigcannons.cannon_control.ControlPitchContraption;
import rbasamoyai.createbigcannons.cannon_control.contraption.PitchOrientedContraptionEntity;

public final class BigCannonBuilds implements SuitExtension {
    public static void register() {
        SuitYourselfApi.register(new BigCannonBuilds());
    }

    @Override
    public void disassemble(ServerSubLevel build) {
        if (build == null || build.isRemoved() || build.getPlot() == null) return;
        ServerLevel level = build.getLevel();
        AABB area = null;
        for (PlotChunkHolder holder : build.getPlot().getLoadedChunks()) {
            ChunkPos pos = holder.getChunk().getPos();
            AABB column = new AABB(pos.getMinBlockX(), level.getMinBuildHeight(), pos.getMinBlockZ(),
                    pos.getMaxBlockX() + 1, level.getMaxBuildHeight(), pos.getMaxBlockZ() + 1);
            area = area == null ? column : area.minmax(column);
        }
        if (area == null) return;
        for (PitchOrientedContraptionEntity cannon : level.getEntities(
                EntityTypeTest.forClass(PitchOrientedContraptionEntity.class), area,
                entity -> entity.isAlive() && Sable.HELPER.getContaining(entity) == build)) {
            if (!(cannon.getController() instanceof ControlPitchContraption.Block mount)) continue;
            if (!mount.isAttachedTo(cannon)) mount.attach(cannon);
            mount.disassemble();
            mount.markForReassembly();
        }
    }

    private BigCannonBuilds() {}
}
