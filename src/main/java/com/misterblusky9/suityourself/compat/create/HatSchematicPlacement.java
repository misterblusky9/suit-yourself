package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.BuildSites;
import com.misterblusky9.suityourself.build.HatLocks;
import com.misterblusky9.suityourself.build.HatFit;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.schematics.SchematicItem;
import dev.ryanhcode.sable.neoforge.mixinterface.compatibility.create.schematics.StructureTemplateExtension;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;


public final class HatSchematicPlacement {
    public static boolean holds(ItemStack stack) {
        return AllItems.SCHEMATIC.isIn(stack) && stack.has(AllDataComponents.SCHEMATIC_FILE);
    }

    public static boolean place(ServerLevel level, ServerPlayer player, BuildHostBlockEntity stand, BlockPos anchor,
                                Rotation rotation, Mirror mirror) {
        ItemStack stack = player.getMainHandItem();
        ServerSubLevel hat = stand.getHat() == null ? null : BuildSites.live(stand.getHat());
        if (!player.isCreative() || !holds(stack) || hat == null || hat.getLevel() != level || !player.mayBuild()
                || HatLocks.locks(stand, player)) return false;
        StructureTemplate template = SchematicItem.loadSchematic(level, stack);
        if (template.getSize().getX() <= 0 || template.getSize().getY() <= 0 || template.getSize().getZ() <= 0) return false;
        if (!((StructureTemplateExtension) template).sable$getSubLevels().isEmpty()) {
            HatFit.fail(player, "suityourself.schematic.too_complex");
            return false;
        }
        HatFit fit = HatFit.of(level, hat, template.getSize(),
                HatFit.templateSolids(template), anchor, rotation, mirror);
        if (!fit.inside()) {
            HatFit.fail(player, "suityourself.schematic.blocked");
            return false;
        }
        template = HatFit.withoutOverlaps(level, template, fit.overlaps());
        StructurePlaceSettings settings = SchematicItem.getSettings(stack, !player.canUseGameMasterBlocks())
                .setRotation(rotation)
                .setMirror(mirror)
                .addProcessor(BlockIgnoreProcessor.AIR);
        template.placeInWorld(level, anchor, anchor, settings, level.random, 2);
        return true;
    }

    private HatSchematicPlacement() {}
}
