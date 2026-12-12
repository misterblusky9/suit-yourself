package com.misterblusky9.suityourself.item;

import net.minecraft.core.Holder;
import net.minecraft.core.cauldron.CauldronInteraction;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

public class PhysicsHarnessItem extends ArmorItem {
    public PhysicsHarnessItem(Holder<ArmorMaterial> material, Properties properties) {
        super(material, Type.CHESTPLATE, properties);
    }

    @Override
    public boolean canElytraFly(ItemStack stack, LivingEntity entity) {
        return true;
    }

    @Override
    public boolean elytraFlightTick(ItemStack stack, LivingEntity entity, int flightTicks) {
        if (!entity.level().isClientSide && (flightTicks + 1) % 10 == 0) entity.gameEvent(GameEvent.ELYTRA_GLIDE);
        return true;
    }

    public static boolean worn(LivingEntity entity) {
        return entity.getItemBySlot(EquipmentSlot.CHEST).is(ModItems.PHYSICS_HARNESS.get());
    }

    public static void registerCauldronWashing(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> CauldronInteraction.WATER.map().put(ModItems.PHYSICS_HARNESS.get(),
                CauldronInteraction.DYED_ITEM));
    }
}
