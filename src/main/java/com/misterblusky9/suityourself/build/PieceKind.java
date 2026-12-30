package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.HardPointItem;
import com.misterblusky9.suityourself.item.HeldBuildItem;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TieredItem;
import net.neoforged.neoforge.common.Tags;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public enum PieceKind {
    HEAD(EquipmentSlot.HEAD, List.of(Bone.HEAD, Bone.HELMET_FRONT_CENTRE_TOP, Bone.HELMET_FRONT_RIGHT_TOP,
            Bone.HELMET_FRONT_LEFT_TOP, Bone.HELMET_FRONT_CENTRE, Bone.HELMET_FRONT_RIGHT, Bone.HELMET_FRONT_LEFT,
            Bone.HELMET_FRONT_CENTRE_LOW, Bone.HELMET_BACK_CENTRE_TOP, Bone.HELMET_BACK_CENTRE,
            Bone.HELMET_BACK_RIGHT_UPPER, Bone.HELMET_BACK_LEFT_UPPER, Bone.HELMET_BACK_RIGHT_OUTER,
            Bone.HELMET_BACK_LEFT_OUTER, Bone.HELMET_BACK_RIGHT_LOW, Bone.HELMET_BACK_LEFT_LOW, Bone.HELMET_TOP_CENTRE,
            Bone.HELMET_TOP_FRONT, Bone.HELMET_TOP_RIGHT, Bone.HELMET_TOP_LEFT, Bone.HELMET_RIGHT_SIDE,
            Bone.HELMET_LEFT_SIDE)),
    CHEST(EquipmentSlot.CHEST, List.of(Bone.CHEST_FRONT_CENTRE_UPPER, Bone.CHEST_FRONT_CENTRE_LOWER,
            Bone.CHEST_FRONT_RIGHT_UPPER, Bone.CHEST_FRONT_RIGHT_MIDDLE, Bone.CHEST_FRONT_RIGHT_LOWER,
            Bone.CHEST_FRONT_LEFT_UPPER, Bone.CHEST_FRONT_LEFT_MIDDLE, Bone.CHEST_FRONT_LEFT_LOWER,
            Bone.CHEST_BACK_CENTRE_1, Bone.CHEST_BACK_CENTRE_2, Bone.CHEST_BACK_CENTRE_3, Bone.CHEST_BACK_CENTRE_4,
            Bone.CHEST_BACK_RIGHT_UPPER, Bone.CHEST_BACK_RIGHT_LOWER, Bone.CHEST_BACK_LEFT_UPPER,
            Bone.CHEST_BACK_LEFT_LOWER, Bone.RIGHT_SHOULDER, Bone.RIGHT_SHOULDER_FRONT, Bone.RIGHT_SHOULDER_BACK,
            Bone.RIGHT_SHOULDER_OUTER, Bone.RIGHT_HAND_END, Bone.LEFT_SHOULDER, Bone.LEFT_SHOULDER_FRONT,
            Bone.LEFT_SHOULDER_BACK, Bone.LEFT_SHOULDER_OUTER, Bone.LEFT_HAND_END)),
    LEGS(EquipmentSlot.LEGS, List.of(Bone.RIGHT_THIGH_FRONT, Bone.RIGHT_THIGH_BACK, Bone.RIGHT_THIGH_OUTER,
            Bone.RIGHT_LEG_FRONT, Bone.RIGHT_LEG_OUTER, Bone.LEFT_THIGH_FRONT, Bone.LEFT_THIGH_BACK,
            Bone.LEFT_THIGH_OUTER, Bone.LEFT_LEG_FRONT, Bone.LEFT_LEG_OUTER, Bone.WAIST_BACK)),
    FEET(EquipmentSlot.FEET, List.of(Bone.RIGHT_SOLE, Bone.LEFT_SOLE)),
    HAND(EquipmentSlot.MAINHAND, List.of(Bone.HAND)),
    TOOL(EquipmentSlot.MAINHAND, List.of(Bone.TOOL_HARD_POINT)),
    GUN(EquipmentSlot.MAINHAND, List.of(Bone.GUN_NECK, Bone.GUN_HARD_POINT)),
    SHIELD(EquipmentSlot.MAINHAND, List.of(Bone.SHIELD_GRIP, Bone.SHIELD_HARD_POINT)),
    PIE_TIN(EquipmentSlot.MAINHAND, List.of(Bone.PIE_TIN)),
    HARD_POINT(null, List.of(Bone.HARD_POINT));

    private final @Nullable EquipmentSlot slot;
    private final List<Bone> bones;

    PieceKind(@Nullable EquipmentSlot slot, List<Bone> bones) {
        this.slot = slot;
        this.bones = bones;
    }

    public @Nullable EquipmentSlot slot() {
        return slot;
    }

    public List<Bone> bones() {
        return bones;
    }

    public boolean held() {
        return slot == EquipmentSlot.MAINHAND;
    }

    public Bone primary() {
        return bones.getFirst();
    }

    public @Nullable Bone hardPoint() {
        return held() && bones.getLast().spot() ? bones.getLast() : null;
    }

    public static @Nullable PieceKind of(ItemStack stack) {
        if (stack.isEmpty()) return null;
        if (stack.getItem() instanceof HardPointItem) return HARD_POINT;
        if (stack.getItem() instanceof HeldBuildItem) {
            Handle handle = Handle.of(stack);
            return handle == null ? HAND : handle.kind();
        }
        EquipmentSlot slot = stack.getEquipmentSlot();
        if (slot == null) {
            Equipable equipable = Equipable.get(stack);
            slot = equipable == null ? null : equipable.getEquipmentSlot();
        }
        if (slot != null) {
            for (PieceKind kind : values()) if (!kind.held() && kind.slot == slot) return kind;
        }
        if (stack.getMaxStackSize() == 1 && (stack.is(Tags.Items.TOOLS) || stack.getItem() instanceof TieredItem))
            return HAND;
        return null;
    }

    public static @Nullable PieceKind wornFrom(EquipmentSlot slot, ItemStack stack) {
        PieceKind kind = of(stack);
        if (kind == null) return null;
        if (kind.held()) return slot.getType() == EquipmentSlot.Type.HAND ? kind : null;
        return kind.slot == slot ? kind : null;
    }
}
