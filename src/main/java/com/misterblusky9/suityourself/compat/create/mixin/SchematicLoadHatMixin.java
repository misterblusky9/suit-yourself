package com.misterblusky9.suityourself.compat.create.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.misterblusky9.suityourself.compat.create.SchematicHats;
import com.simibubi.create.content.schematics.SchematicItem;
import net.minecraft.core.HolderGetter;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = SchematicItem.class, remap = false)
public abstract class SchematicLoadHatMixin {
    @WrapOperation(
            method = "loadSchematic",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/levelgen/structure/templatesystem/StructureTemplate;load(Lnet/minecraft/core/HolderGetter;Lnet/minecraft/nbt/CompoundTag;)V"
            ),
            remap = false
    )
    private static void suityourself$leaveHatsOut(
            StructureTemplate template,
            HolderGetter<Block> blocks,
            CompoundTag schematic,
            Operation<Void> original
    ) {
        SchematicHats.strip(schematic);
        original.call(template, blocks, schematic);
    }
}
