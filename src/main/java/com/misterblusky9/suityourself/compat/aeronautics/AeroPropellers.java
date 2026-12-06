package com.misterblusky9.suityourself.compat.aeronautics;

import com.simibubi.create.content.contraptions.bearing.BearingBlock;
import dev.eriksonn.aeronautics.content.blocks.propeller.bearing.contraption.PropellerBearingContraptionEntity;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.entity.Entity;
import net.neoforged.fml.ModList;

public final class AeroPropellers {
    public static final boolean LOADED = ModList.get().isLoaded("aeronautics");

    public static void write(Entity entity, CompoundTag entry) {
        if (!(entity instanceof PropellerBearingContraptionEntity propeller)) return;
        Direction facing = propeller.getBearingEntity() == null ? propeller.direction
                : propeller.getBearingEntity().getBlockState().getValue(BearingBlock.FACING);
        entry.putInt("aero_facing", facing.get3DDataValue());
        entry.putFloat("aero_qx", propeller.tiltQuat.x());
        entry.putFloat("aero_qy", propeller.tiltQuat.y());
        entry.putFloat("aero_qz", propeller.tiltQuat.z());
        entry.putFloat("aero_qw", propeller.tiltQuat.w());
    }

    public static void read(Entity model, CompoundTag entry) {
        if (!(model instanceof PropellerBearingContraptionEntity propeller) || !entry.contains("aero_facing", Tag.TAG_INT))
            return;
        propeller.direction = Direction.from3DDataValue(entry.getInt("aero_facing"));
        propeller.previousTiltQuat.set(propeller.tiltQuat);
        propeller.tiltQuat.set(entry.getFloat("aero_qx"), entry.getFloat("aero_qy"),
                entry.getFloat("aero_qz"), entry.getFloat("aero_qw"));
    }

    private AeroPropellers() {}
}
