package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.build.Pieces;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class HardPointItem extends Item {
    public static final double SCALE = 1.0 / 16.0;

    public HardPointItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        Component title = Pieces.title(stack);
        return title == null ? super.getName(stack) : title;
    }
}
