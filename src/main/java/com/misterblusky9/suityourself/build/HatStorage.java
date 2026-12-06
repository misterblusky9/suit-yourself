package com.misterblusky9.suityourself.build;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

public final class HatStorage extends SavedData {
    public static final String FILE_ID = "suityourself_hats";
    private static final String EPOCH = "epoch";
    private static final String CARRIER = "carrier";
    private static final String MODIFIED = "modified";

    private final Map<UUID, CompoundTag> entries = new HashMap<>();

    public static HatStorage getOrLoad(ServerLevel level) {
        return level.getChunkSource().getDataStorage().computeIfAbsent(
                new Factory<>(HatStorage::new, (tag, provider) -> load(tag), DataFixTypes.LEVEL), FILE_ID);
    }

    private static HatStorage load(CompoundTag tag) {
        HatStorage data = new HatStorage();
        CompoundTag entries = tag.getCompound("entries");
        for (String key : entries.getAllKeys()) {
            try {
                data.entries.put(UUID.fromString(key), entries.getCompound(key).copy());
            } catch (IllegalArgumentException ignored) {
            }
        }
        return data;
    }

    public void put(UUID token, CompoundTag subLevelTag) {
        CompoundTag stored = subLevelTag.copy();
        stored.putLong(MODIFIED, System.currentTimeMillis());
        entries.put(token, stored);
        setDirty();
    }

    public void commitCapture(ServerLevel level, @Nullable ServerPlayer holder) {
        level.getChunkSource().getDataStorage().save();
        level.save(null, false, false);
        if (holder != null) holder.getServer().getPlayerList().saveAll();
    }

    public @Nullable CompoundTag getCopy(UUID token) {
        CompoundTag tag = entries.get(token);
        return tag == null ? null : tag.copy();
    }

    public @Nullable CompoundTag peek(UUID token) {
        return entries.get(token);
    }

    public boolean edit(UUID token, Consumer<CompoundTag> change) {
        CompoundTag tag = entries.get(token);
        if (tag == null) return false;
        change.accept(tag);
        tag.putLong(MODIFIED, System.currentTimeMillis());
        setDirty();
        return true;
    }

    public void remove(UUID token) {
        if (entries.remove(token) != null) setDirty();
    }

    public boolean contains(UUID token) {
        return entries.containsKey(token);
    }

    public void remember(UUID token, ItemStack carrier, HolderLookup.Provider registries) {
        CompoundTag tag = entries.get(token);
        if (tag == null || carrier.isEmpty()) return;
        Tag saved = carrier.save(registries);
        if (saved.equals(tag.get(CARRIER))) return;
        tag.put(CARRIER, saved);
        setDirty();
    }

    public ItemStack carrier(UUID token, HolderLookup.Provider registries) {
        CompoundTag tag = entries.get(token);
        return tag == null || !tag.contains(CARRIER, Tag.TAG_COMPOUND) ? ItemStack.EMPTY
                : ItemStack.parseOptional(registries, tag.getCompound(CARRIER));
    }

    public long modified(UUID token) {
        CompoundTag tag = entries.get(token);
        return tag == null ? 0L : tag.getLong(MODIFIED);
    }

    public Set<UUID> tokens() {
        return Set.copyOf(entries.keySet());
    }

    public int epoch(UUID token) {
        CompoundTag tag = entries.get(token);
        return tag == null ? 0 : tag.getInt(EPOCH);
    }

    public int claim(UUID token) {
        CompoundTag tag = entries.get(token);
        if (tag == null) return 0;
        int epoch = tag.getInt(EPOCH) + 1;
        tag.putInt(EPOCH, epoch);
        tag.putLong(MODIFIED, System.currentTimeMillis());
        setDirty();
        return epoch;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        CompoundTag entriesTag = new CompoundTag();
        for (Map.Entry<UUID, CompoundTag> entry : entries.entrySet())
            entriesTag.put(entry.getKey().toString(), entry.getValue().copy());
        tag.put("entries", entriesTag);
        return tag;
    }
}
