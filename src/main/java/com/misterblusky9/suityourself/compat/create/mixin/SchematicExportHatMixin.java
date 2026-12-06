package com.misterblusky9.suityourself.compat.create.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.misterblusky9.suityourself.compat.create.SchematicHats;
import com.simibubi.create.content.schematics.SchematicExport;
import net.minecraft.nbt.CompoundTag;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.OutputStream;

@Mixin(value = SchematicExport.class, remap = false)
public abstract class SchematicExportHatMixin {
    @WrapOperation(
            method = "saveSchematic",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/nbt/NbtIo;writeCompressed(Lnet/minecraft/nbt/CompoundTag;Ljava/io/OutputStream;)V"
            ),
            remap = false
    )
    private static void suityourself$leaveHatsOut(CompoundTag data, OutputStream out, Operation<Void> original) {
        SchematicHats.strip(data);
        original.call(data, out);
    }
}
