package com.misterblusky9.suityourself.build;

import com.misterblusky9.suityourself.item.HeldBuildItem;
import dev.ryanhcode.sable.companion.math.Pose3d;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaterniond;
import org.joml.Vector3dc;

import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

public final class HeldBuilds {
    private static final String FRONT = "suityourself_held_front";

    public static boolean is(ItemStack stack) {
        return stack.getItem() instanceof HeldBuildItem && Pieces.lead(stack) != null;
    }

    private static Direction front(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        CompoundTag tag = data == null ? null : data.getUnsafe();
        return tag == null || !tag.contains(FRONT, Tag.TAG_INT) ? Direction.NORTH
                : Direction.from2DDataValue(tag.getInt(FRONT));
    }

    public static Quaterniond turn(ItemStack stack) {
        return is(stack) ? new Quaterniond().rotateY(Math.toRadians(180.0 + front(stack).toYRot())) : new Quaterniond();
    }

    public static Pose3d frame(WearerRig.State state, ItemStack stack, Bone bone, @Nullable HumanoidArm arm,
                               Vector3dc rotationPoint) {
        double scale = BuildSites.gridScale(stack, bone);
        Handle handle = bone.part() == Bone.Part.HAND ? Handle.of(stack) : null;
        Pose3d pose = handle != null ? WearerRig.held(state, handle, bone, arm, rotationPoint)
                : WearerRig.frame(state, bone, arm, rotationPoint, scale);
        pose.orientation().mul(Pieces.turn(stack, bone));
        if (handle != null) return pose;
        if (bone == Bone.HAND) pose.orientation().mul(WearerRig.aim(state, arm)).mul(turn(stack));
        return pose;
    }

    public static @Nullable HumanoidArm aiming(LivingEntity wearer) {
        if (!(wearer instanceof Player)) return null;
        if (aims(wearer.getMainHandItem())) return wearer.getMainArm();
        return aims(wearer.getOffhandItem()) ? wearer.getMainArm().getOpposite() : null;
    }

    public static @Nullable HumanoidArm raised(LivingEntity wearer) {
        if (!wearer.isUsingItem()) return null;
        Handle handle = Handle.of(wearer.getUseItem());
        if (handle == null || !handle.shields()) return null;
        return wearer.getUsedItemHand() == InteractionHand.MAIN_HAND ? wearer.getMainArm() : wearer.getMainArm().getOpposite();
    }

    static boolean gun(LivingEntity wearer, ItemStack stack) {
        Handle handle = Handle.of(stack);
        return handle == null ? wearer instanceof Player && aims(stack) : handle.aimed();
    }

    private static boolean aims(ItemStack stack) {
        return stack.getItem() instanceof HeldBuildItem && Handle.of(stack) == null;
    }

    public static List<InteractionHand> hands(Player player) {
        if (!is(player.getMainHandItem())) return List.of(InteractionHand.MAIN_HAND, InteractionHand.OFF_HAND);
        return player.getOffhandItem().isEmpty() ? List.of(InteractionHand.MAIN_HAND)
                : List.of(InteractionHand.OFF_HAND, InteractionHand.MAIN_HAND);
    }

    public static <T> T use(Player player, InteractionHand hand, Function<InteractionHand, T> use) {
        if (is(player.getItemInHand(hand))) return swapped(player, slot(player, hand), ItemStack.EMPTY, () -> use.apply(hand));
        if (hand != InteractionHand.OFF_HAND || !is(player.getMainHandItem())) return use.apply(hand);
        Inventory inventory = player.getInventory();
        int main = slot(player, InteractionHand.MAIN_HAND);
        ItemStack lent = player.getOffhandItem();
        ItemStack[] left = {lent};
        T result;
        inventory.setItem(Inventory.SLOT_OFFHAND, ItemStack.EMPTY);
        try {
            result = swapped(player, main, lent, () -> {
                try {
                    return use.apply(InteractionHand.MAIN_HAND);
                } finally {
                    left[0] = inventory.getItem(main);
                    inventory.setItem(main, ItemStack.EMPTY);
                }
            });
        } finally {
            ItemStack gained = inventory.getItem(Inventory.SLOT_OFFHAND);
            inventory.setItem(Inventory.SLOT_OFFHAND, left[0]);
            if (!gained.isEmpty()) inventory.placeItemBackInInventory(gained);
        }
        return result;
    }

    private static int slot(Player player, InteractionHand hand) {
        return hand == InteractionHand.MAIN_HAND ? player.getInventory().selected : Inventory.SLOT_OFFHAND;
    }

    private static <T> T swapped(Player player, int slot, ItemStack with, Supplier<T> use) {
        Inventory inventory = player.getInventory();
        ItemStack held = inventory.getItem(slot);
        inventory.setItem(slot, with);
        try {
            return use.get();
        } finally {
            ItemStack gained = inventory.getItem(slot);
            inventory.setItem(slot, held);
            if (!gained.isEmpty()) inventory.placeItemBackInInventory(gained);
        }
    }

    private HeldBuilds() {}
}
