package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.HeldBuildItem;
import com.misterblusky9.suityourself.item.ModItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

public final class Pieces {
    static final String BONES = "suityourself_bones";
    private static final String ITEM = "item";
    private static final String TOKEN = "token";
    private static final String EPOCH = "epoch";
    private static final String CREATOR = "creator";
    private static final String NAME = "name";
    private static final String OFFSET = "offset";
    private static final String UPRIGHT = "upright";
    static final String UPRIGHT_ITEM = "suityourself_upright";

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

    public static @Nullable String name(ItemStack stack, Bone bone) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag section = bone.primary() ? data == null ? null : data.getUnsafe() : section(stack, bone);
        String name = section == null ? "" : section.getString(bone.primary() ? BuildHostBlockEntity.NAME : NAME);
        return name.isBlank() ? null : name;
    }

    public static @Nullable Component title(ItemStack stack) {
        for (Bone bone : built(stack)) {
            String name = name(stack, bone);
            if (name != null) return Component.literal(name).withStyle(ChatFormatting.ITALIC);
        }
        return null;
    }

    public static void stampName(ItemStack stack, Bone bone, @Nullable String name) {
        if (name != null && name.isBlank()) name = null;
        if (name != null && stack.getItem() instanceof HeldBuildItem) stack.remove(DataComponents.ITEM_NAME);
        if (Objects.equals(name, name(stack, bone))) return;
        CompoundTag data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        writeName(data, bone, name);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
    }

    static void writeName(CompoundTag data, Bone bone, @Nullable String name) {
        CompoundTag bones = data.getCompound(BONES);
        if (!bone.primary() && !bones.contains(bone.getSerializedName())) return;
        CompoundTag section = bone.primary() ? data : bones.getCompound(bone.getSerializedName());
        String key = bone.primary() ? BuildHostBlockEntity.NAME : NAME;
        if (name == null || name.isBlank()) section.remove(key);
        else section.putString(key, name);
    }

    public static int[] offset(ItemStack stack, Bone bone) {
        if (bone.primary()) return BuildSites.offset(stack);
        CompoundTag section = section(stack, bone);
        int[] offset = section == null ? new int[0] : section.getIntArray(OFFSET);
        return offset.length == 3 ? offset : new int[3];
    }

    public static boolean upright(ItemStack stack, Bone bone) {
        if (bone == Bone.HARD_POINT) {
            CustomData data = stack.get(DataComponents.CUSTOM_DATA);
            return BuildHostBlockEntity.token(stack) == null || data.contains(UPRIGHT_ITEM);
        }
        CompoundTag section = section(stack, bone);
        return section != null && upright(section, bone);
    }

    private static boolean upright(CompoundTag section, Bone bone) {
        return section.hasUUID(TOKEN) ? section.getBoolean(UPRIGHT) : bone.facing() == Bone.Facing.UP;
    }

    public static Quaterniond turn(ItemStack stack, Bone bone) {
        return upright(stack, bone) ? Bone.Facing.UP.turn().conjugate() : new Quaterniond();
    }

    public static boolean mounted(ItemStack stack, Bone bone) {
        if (stack.isEmpty()) return false;
        if (!bone.primary()) return section(stack, bone) != null;
        Bone hardPoint = bone.kind().hardPoint();
        return hardPoint == null || section(stack, hardPoint) == null || token(stack, bone) != null;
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
            String name = name(hardPoint, Bone.HARD_POINT);
            if (name != null) section.putString(NAME, name);
            int[] offset = BuildSites.offset(hardPoint);
            if (offset[0] != 0 || offset[1] != 0 || offset[2] != 0) section.putIntArray(OFFSET, offset);
            if (upright(hardPoint, Bone.HARD_POINT)) section.putBoolean(UPRIGHT, true);
        }
        bones.put(spot.getSerializedName(), section);
        data.put(BONES, bones);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        return true;
    }

    public static void splitToolHardPoint(ItemStack stack) {
        UUID token = BuildHostBlockEntity.token(stack);
        if (token == null || PieceKind.of(stack) != PieceKind.TOOL || section(stack, Bone.TOOL_HARD_POINT) != null) return;
        CompoundTag label = new CompoundTag();
        BuildHostBlockEntity.writeLabel(label, token, BuildHostBlockEntity.epoch(stack), BuildHostBlockEntity.creator(stack),
                BuildSites.offset(stack));
        writeName(label, Bone.HARD_POINT, name(stack, Bone.HAND));
        label.putBoolean(UPRIGHT_ITEM, true);
        ItemStack hardPoint = new ItemStack(ModItems.HARD_POINT.get());
        hardPoint.set(DataComponents.CUSTOM_DATA, CustomData.of(label));
        CompoundTag data = stack.get(DataComponents.CUSTOM_DATA).copyTag();
        BuildHostBlockEntity.writeLabel(data, null, 0, null, new int[3]);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(data));
        mount(stack, Bone.TOOL_HARD_POINT, hardPoint);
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
            writeName(label, Bone.HARD_POINT, section.getString(NAME));
            if (upright(section, spot)) label.putBoolean(UPRIGHT_ITEM, true);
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

    static void retoken(ItemStack stack, Bone bone, UUID token, int epoch) {
        if (bone.primary()) {
            BuildHostBlockEntity.retoken(stack, token);
            BuildHostBlockEntity.stampEpoch(stack, epoch);
            return;
        }
        edit(stack, bone, section -> {
            section.putUUID(TOKEN, token);
            if (epoch == 0) section.remove(EPOCH);
            else section.putInt(EPOCH, epoch);
        });
    }

    public static @Nullable UUID lead(ItemStack stack) {
        UUID primary = BuildHostBlockEntity.token(stack);
        if (primary != null) return primary;
        List<Bone> built = built(stack);
        return built.isEmpty() ? null : token(stack, built.getFirst());
    }

    static void write(CompoundTag data, Bone bone, @Nullable UUID token, int epoch, @Nullable String creator,
                      int[] offset) {
        if (bone.primary()) {
            boolean upright = bone == Bone.HARD_POINT && (!data.hasUUID(BuildHostBlockEntity.TOKEN) || data.contains(UPRIGHT_ITEM));
            BuildHostBlockEntity.writeLabel(data, token, epoch, creator, offset);
            if (upright && token != null) data.putBoolean(UPRIGHT_ITEM, true);
            return;
        }
        CompoundTag bones = data.getCompound(BONES);
        if (!bones.contains(bone.getSerializedName())) return;
        CompoundTag section = bones.getCompound(bone.getSerializedName());
        boolean upright = upright(section, bone);
        clear(section);
        if (token != null) {
            section.putUUID(TOKEN, token);
            if (upright) section.putBoolean(UPRIGHT, true);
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
                && (spot.part() != Bone.Part.HEAD || stack.getItem() instanceof ArmorItem)
                && (spot.part() != Bone.Part.HAND || token(stack, spot.kind().primary()) == null);
    }

    public static boolean any(ItemStack stack) {
        return !built(stack).isEmpty();
    }

    public static boolean carries(ItemStack stack, UUID token) {
        for (Bone bone : built(stack)) if (token.equals(token(stack, bone))) return true;
        return false;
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
        section.remove(NAME);
        section.remove(OFFSET);
        section.remove(UPRIGHT);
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
