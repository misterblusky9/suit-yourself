package com.misterblusky9.suityourself.compat.simulated;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class HandheldDiagramItem extends Item {
    public HandheldDiagramItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide() && HandheldDiagramClient.open(player, hand)) return InteractionResultHolder.success(stack);
        return InteractionResultHolder.pass(stack);
    }
}
