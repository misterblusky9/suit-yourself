package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.item.ModItems;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.Tags;

public final class PoseTool {
    public static boolean is(ItemStack stack) {
        return isWrench(stack) || stack.is(Items.STICK);
    }

    public static boolean isWrench(ItemStack stack) {
        return stack.is(Tags.Items.TOOLS_WRENCH) || stack.is(ModItems.WRENCH.get());
    }

    public static boolean holdsWrench(Player player) {
        return isWrench(player.getMainHandItem()) || isWrench(player.getOffhandItem());
    }

    public static boolean held(Player player) {
        return is(player.getMainHandItem()) || is(player.getOffhandItem());
    }

    private PoseTool() {}
}
