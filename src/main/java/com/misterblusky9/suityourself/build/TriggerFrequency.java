package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.ModDataComponents;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Arrays;
import java.util.List;

public final class TriggerFrequency {
    public static final int LINK = 2;
    public static final int SIZE = LINK * 2;
    public static final List<ItemStack> NONE = List.of(ItemStack.EMPTY, ItemStack.EMPTY,
            ItemStack.EMPTY, ItemStack.EMPTY);
    private static final String[] KEYS = {"first", "last", "use_first", "use_last"};

    public static List<ItemStack> of(ItemStack handle, HolderLookup.Provider registries) {
        CustomData data = handle.get(ModDataComponents.TRIGGER_LINK.get());
        if (data == null) return NONE;
        CompoundTag tag = data.copyTag();
        return Arrays.stream(KEYS).map(key -> ItemStack.parseOptional(registries, tag.getCompound(key))).toList();
    }

    public static void set(ItemStack handle, int index, ItemStack frequency, HolderLookup.Provider registries) {
        if (index < 0 || index >= SIZE) return;
        CustomData data = handle.get(ModDataComponents.TRIGGER_LINK.get());
        CompoundTag tag = data == null ? new CompoundTag() : data.copyTag();
        if (frequency.isEmpty()) tag.remove(KEYS[index]);
        else tag.put(KEYS[index], frequency.copyWithCount(1).save(registries));
        if (tag.isEmpty()) handle.remove(ModDataComponents.TRIGGER_LINK.get());
        else handle.set(ModDataComponents.TRIGGER_LINK.get(), CustomData.of(tag));
    }

    private TriggerFrequency() {}
}
