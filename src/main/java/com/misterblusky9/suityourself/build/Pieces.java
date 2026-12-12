package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class Pieces {
    static final String BONES = "suityourself_bones";
    private static final String ITEM = "item";
    private static final String TOKEN = "token";
    private static final String EPOCH = "epoch";
    private static final String CREATOR = "creator";
    private static final String OFFSET = "offset";

    public static @Nullable UUID token(ItemStack stack, Bone bone) {
        if (bone.primary()) return BuildHostBlockEntity.token(stack);
        CompoundTag section = section(stack, bone);
        return section != null && section.hasUUID(TOKEN) ? section.getUUID(TOKEN) : null;
    }

    public static int epoch(ItemStack stack, Bone bone) {
        if (bone.primary()) return BuildHostBlockEntity.epoch(stack);
        CompoundTag section = section(stack, bone);
        return section == null ? 0 : section.getInt(EPOCH);
    }

    public static @Nullable String creator(ItemStack stack, Bone bone) {
        if (bone.primary()) return BuildHostBlockEntity.creator(stack);
        CompoundTag section = section(stack, bone);
        return section != null && section.contains(CREATOR) ? section.getString(CREATOR) : null;
    }

    public static int[] offset(ItemStack stack, Bone bone) {
        if (bone.primary()) return BuildSites.offset(stack);
        CompoundTag section = section(stack, bone);
        int[] offset = section == null ? new int[0] : section.getIntArray(OFFSET);
        return offset.length == 3 ? offset : new int[3];
    }

    public static boolean mounted(ItemStack stack, Bone bone) {
        if (stack.isEmpty()) return false;
        return bone.primary() || section(stack, bone) != null;
    }

    public static List<Bone> mounts(ItemStack stack) {
        PieceKind kind = PieceKind.of(stack);
        List<Bone> mounts = new ArrayList<>();
        if (kind == null) return mounts;
        for (Bone bone : kind.bones()) if (bone.spot() && section(stack, bone) != null) mounts.add(bone);
        return mounts;
    }

    public static boolean mount(ItemStack stack, Bone spot, ItemStack hardPoint) {
        if (!mountable(stack, spot) || section(stack, spot) != null) return false;
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag bones = data.getCompound(BONES);
        CompoundTag section = new CompoundTag();
        section.putString(ITEM, BuiltInRegistries.ITEM.getKey(hardPoint.getItem()).toString());
        UUID token = BuildHostBlockEntity.token(hardPoint);
        if (token != null) {
            section.putUUID(TOKEN, token);
            int epoch = BuildHostBlockEntity.epoch(hardPoint);
            if (epoch != 0) section.putInt(EPOCH, epoch);
            String creator = BuildHostBlockEntity.creator(hardPoint);
            if (creator != null) section.putString(CREATOR, creator);
            int[] offset = BuildSites.offset(hardPoint);
            if (offset[0] != 0 || offset[1] != 0 || offset[2] != 0) section.putIntArray(OFFSET, offset);
        }
        bones.put(spot.getSerializedName(), section);
        data.put(BONES, bones);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return true;
    }

    public static ItemStack unmount(ItemStack stack, Bone spot) {
        CompoundTag section = section(stack, spot);
        if (section == null) return ItemStack.EMPTY;
        Item item = ModItems.HARD_POINT.get();
        ResourceLocation id = ResourceLocation.tryParse(section.getString(ITEM));
        if (id != null && BuiltInRegistries.ITEM.containsKey(id)) item = BuiltInRegistries.ITEM.get(id);
        if (item == Items.AIR) item = ModItems.HARD_POINT.get();
        ItemStack hardPoint = new ItemStack(item);
        if (section.hasUUID(TOKEN)) {
            CompoundTag label = new CompoundTag();
            int[] offset = section.getIntArray(OFFSET);
            BuildHostBlockEntity.writeLabel(label, section.getUUID(TOKEN), section.getInt(EPOCH),
                    section.contains(CREATOR) ? section.getString(CREATOR) : null,
                    offset.length == 3 ? offset : new int[3]);
            hardPoint.set(DataComponents.CUSTOM_DATA, CustomData.of(label));
        }
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag bones = data.getCompound(BONES);
        bones.remove(spot.getSerializedName());
        if (bones.isEmpty()) data.remove(BONES);
        else data.put(BONES, bones);
        if (data.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return hardPoint;
    }

    public static void stampEpoch(ItemStack stack, Bone bone, int epoch) {
        if (bone.primary()) {
            BuildHostBlockEntity.stampEpoch(stack, epoch);
            return;
        }
        edit(stack, bone, section -> {
            if (epoch == 0) section.remove(EPOCH);
            else section.putInt(EPOCH, epoch);
        });
    }

    public static void stampCreator(ItemStack stack, Bone bone, String creator) {
        if (bone.primary()) {
            BuildHostBlockEntity.stampCreator(stack, creator);
            return;
        }
        edit(stack, bone, section -> section.putString(CREATOR, creator));
    }

    static void write(CompoundTag data, Bone bone, @Nullable UUID token, int epoch, @Nullable String creator,
                      int[] offset) {
        if (bone.primary()) {
            BuildHostBlockEntity.writeLabel(data, token, epoch, creator, offset);
            return;
        }
        CompoundTag bones = data.getCompound(BONES);
        if (!bones.contains(bone.getSerializedName())) return;
        CompoundTag section = bones.getCompound(bone.getSerializedName());
        clear(section);
        if (token != null) {
            section.putUUID(TOKEN, token);
            if (epoch != 0) section.putInt(EPOCH, epoch);
            if (creator != null) section.putString(CREATOR, creator);
            if (offset[0] != 0 || offset[1] != 0 || offset[2] != 0) section.putIntArray(OFFSET, offset.clone());
        }
        bones.put(bone.getSerializedName(), section);
        data.put(BONES, bones);
    }

    public static List<Bone> built(ItemStack stack) {
        PieceKind kind = PieceKind.of(stack);
        List<Bone> built = new ArrayList<>();
        if (kind == null) {
            if (BuildHostBlockEntity.token(stack) != null) built.add(Bone.HEAD);
            return built;
        }
        for (Bone bone : kind.bones()) if (token(stack, bone) != null) built.add(bone);
        return built;
    }

    public static boolean mountable(ItemStack stack, Bone spot) {
        return spot.spot() && PieceKind.of(stack) == spot.kind()
                && (spot.part() != Bone.Part.HEAD || stack.getItem() instanceof ArmorItem);
    }

    public static boolean any(ItemStack stack) {
        return !built(stack).isEmpty();
    }

    static boolean anyBuilt(CompoundTag data) {
        CompoundTag bones = data.getCompound(BONES);
        for (String key : bones.getAllKeys()) if (bones.getCompound(key).hasUUID(TOKEN)) return true;
        return false;
    }

    public static @Nullable String maker(ItemStack stack) {
        List<Bone> built = built(stack);
        return built.isEmpty() ? null : creator(stack, built.getFirst());
    }

    public static ItemStack withMountsOf(ItemStack source, ItemStack target) {
        ItemStack result = target.copyWithCount(1);
        CustomData from = source.get(DataComponents.CUSTOM_DATA);
        if (from == null || !from.contains(BONES)) return result;
        CompoundTag data = result.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        data.put(BONES, from.copyTag().getCompound(BONES));
        result.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return result;
    }

    public static void dropMounts(ItemStack stack) {
        CustomData from = stack.get(DataComponents.CUSTOM_DATA);
        if (from == null || !from.contains(BONES)) return;
        CompoundTag data = from.copyTag();
        data.remove(BONES);
        if (data.isEmpty()) stack.remove(DataComponents.CUSTOM_DATA);
        else stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    static boolean clearBones(CompoundTag data) {
        if (!data.contains(BONES)) return false;
        CompoundTag bones = data.getCompound(BONES);
        boolean changed = false;
        for (String key : bones.getAllKeys()) {
            CompoundTag section = bones.getCompound(key);
            changed |= section.contains(TOKEN);
            clear(section);
            bones.put(key, section);
        }
        data.put(BONES, bones);
        return changed;
    }

    private static void clear(CompoundTag section) {
        section.remove(TOKEN);
        section.remove(EPOCH);
        section.remove(CREATOR);
        section.remove(OFFSET);
    }

    private static @Nullable CompoundTag section(ItemStack stack, Bone bone) {
        if (bone.primary()) return null;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(BONES)) return null;
        CompoundTag bones = data.copyTag().getCompound(BONES);
        return bones.contains(bone.getSerializedName()) ? bones.getCompound(bone.getSerializedName()) : null;
    }

    private static void edit(ItemStack stack, Bone bone, java.util.function.Consumer<CompoundTag> edit) {
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag bones = data.getCompound(BONES);
        if (!bones.contains(bone.getSerializedName())) return;
        CompoundTag section = bones.getCompound(bone.getSerializedName());
        edit.accept(section);
        bones.put(bone.getSerializedName(), section);
        data.put(BONES, bones);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    private Pieces() {}
}
