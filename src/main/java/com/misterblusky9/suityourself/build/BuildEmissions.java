package com.misterblusky9.suityourself.build;

import com.misterblusky9.pym.api.Hosted;
import com.misterblusky9.pym.api.Pym;
import com.misterblusky9.pym.api.ScaleBounds;
import com.simibubi.create.content.logistics.box.PackageEntity;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

import java.util.Map;
import java.util.WeakHashMap;

public final class BuildEmissions {
    private static final Map<Entity, Double> LEAVING = new WeakHashMap<>();

    public static void leave(SubLevel build, Entity entity, Runnable kick) {
        if (!emitted(build, entity)) {
            kick.run();
            return;
        }
        double scale = build.logicalPose().scale().x();
        if (!ScaleBounds.isValid(scale) || ScaleBounds.same(scale, 1.0D)) {
            kick.run();
            return;
        }
        Vec3 thrown = build.logicalPose().transformNormal(entity.getDeltaMovement());
        kick.run();
        if (!Pym.entities().setScale(entity, scale, 0)) return;
        entity.setDeltaMovement(entity.getDeltaMovement().add(thrown.scale(1.0D / scale - 1.0D)));
        LEAVING.put(entity, scale);
    }

    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;
        Double scale = LEAVING.remove(event.getEntity());
        if (scale == null || ScaleBounds.same(scale, Pym.entities().target(event.getEntity()))) return;
        Pym.entities().setScale(event.getEntity(), scale, 0);
    }

    private static boolean emitted(SubLevel build, Entity entity) {
        return !entity.level().isClientSide()
                && !entity.isAddedToLevel()
                && (entity instanceof ItemEntity || entity instanceof ExperienceOrb || entity instanceof PackageEntity)
                && Hosted.isHosted(build)
                && ScaleBounds.same(1.0D, Pym.entities().target(entity));
    }

    private BuildEmissions() {}
}
