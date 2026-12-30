package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.block.ModBlockEntities;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.BuildHostBlock;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.Set;

public final class SchematicHats {
    private static final String SUB_LEVELS = "sub_levels";
    private static final String CUSTOM_DATA = "minecraft:custom_data";

    public static void strip(CompoundTag schematic) {
        ListTag subLevels = schematic.getList(SUB_LEVELS, Tag.TAG_COMPOUND);
        subLevels.removeIf(subLevel -> scaffolded((CompoundTag) subLevel));
        if (subLevels.isEmpty()) schematic.remove(SUB_LEVELS);
        for (int i = 0; i < subLevels.size(); i++) template(subLevels.getCompound(i));
        template(schematic);
    }

    private static Set<String> scaffolds() {
        return Set.of(ModBlocks.HAT_DUMMY.getId().toString(), ModBlocks.HARD_POINT.getId().toString(),
                ModBlocks.SHAFTED_HARD_POINT.getId().toString());
    }

    private static Set<String> stands() {
        return Set.of(ModBlocks.HAT_STAND.getId().toString(), ModBlocks.TALL_HAT_STAND.getId().toString());
    }

    private static boolean scaffolded(CompoundTag template) {
        ListTag palette = template.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < palette.size(); i++)
            if (scaffolds().contains(palette.getCompound(i).getString("Name"))) return true;
        return false;
    }

    private static void template(CompoundTag template) {
        ListTag palette = template.getList("palette", Tag.TAG_COMPOUND);
        for (int i = 0; i < palette.size(); i++) {
            CompoundTag state = palette.getCompound(i);
            String name = state.getString("Name");
            if (scaffolds().contains(name)) {
                state.putString("Name", "minecraft:air");
                state.remove("Properties");
            } else if (stands().contains(name) && state.getCompound("Properties").contains(BuildHostBlock.ACTIVE.getName())) {
                state.getCompound("Properties").putString(BuildHostBlock.ACTIVE.getName(), "false");
            }
        }
        ListTag blocks = template.getList("blocks", Tag.TAG_COMPOUND);
        for (int i = 0; i < blocks.size(); i++) {
            CompoundTag block = blocks.getCompound(i);
            if (!block.contains("nbt", Tag.TAG_COMPOUND)) continue;
            CompoundTag saved = block.getCompound("nbt");
            if (ModBlockEntities.HAT_STAND.getId().toString().equals(saved.getString("id"))) BuildHostBlockEntity.empty(saved);
            stacks(saved);
        }
        ListTag entities = template.getList("entities", Tag.TAG_COMPOUND);
        for (int i = 0; i < entities.size(); i++) stacks(entities.getCompound(i).getCompound("nbt"));
    }

    private static void stacks(Tag tag) {
        if (tag instanceof ListTag list) {
            for (Tag entry : list) stacks(entry);
            return;
        }
        if (!(tag instanceof CompoundTag compound)) return;
        if (compound.contains("id", Tag.TAG_STRING) && compound.getCompound("components").contains(CUSTOM_DATA, Tag.TAG_COMPOUND)) {
            CompoundTag components = compound.getCompound("components");
            CompoundTag data = components.getCompound(CUSTOM_DATA);
            if (BuildHostBlockEntity.strip(data)) {
                if (data.isEmpty()) components.remove(CUSTOM_DATA);
                if (components.isEmpty()) compound.remove("components");
            }
        }
        for (String key : compound.getAllKeys()) stacks(compound.get(key));
    }

    private SchematicHats() {}
}
