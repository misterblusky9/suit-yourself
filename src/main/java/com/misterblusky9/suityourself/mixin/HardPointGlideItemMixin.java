package com.misterblusky9.suityourself.mixin;

import com.misterblusky9.suityourself.build.SuitDynamics;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.neoforge.common.extensions.IItemStackExtension;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

@Mixin(ItemStack.class)
public abstract class HardPointGlideItemMixin implements IItemStackExtension {
    @Unique
    private boolean suityourself$builtChest(LivingEntity entity) {
        ItemStack stack = (ItemStack) (Object) this;
        return entity instanceof Player player && !stack.isEmpty()
                && player.getItemBySlot(EquipmentSlot.CHEST) == stack
                && SuitDynamics.hasBuiltArmor(player);
    }

    @Override
    public boolean canElytraFly(LivingEntity entity) {
        ItemStack stack = (ItemStack) (Object) this;
        return stack.getItem().canElytraFly(stack, entity) || suityourself$builtChest(entity);
    }

    @Override
    public boolean elytraFlightTick(LivingEntity entity, int flightTicks) {
        ItemStack stack = (ItemStack) (Object) this;
        if (!suityourself$builtChest(entity) || stack.getItem().canElytraFly(stack, entity))
            return stack.getItem().elytraFlightTick(stack, entity, flightTicks);
        if (!entity.level().isClientSide && (flightTicks + 1) % 10 == 0)
            entity.gameEvent(GameEvent.ELYTRA_GLIDE);
        return true;
    }
}
