package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.block.ModBlocks;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.List;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(SuitYourself.MOD_ID);
    public static final DeferredRegister<ArmorMaterial> ARMOR_MATERIALS =
            DeferredRegister.create(Registries.ARMOR_MATERIAL, SuitYourself.MOD_ID);

    public static final DeferredItem<HatStandItem> HAT_STAND = ITEMS.register(
            "hat_stand", () -> new HatStandItem(ModBlocks.HAT_STAND.get(), new Item.Properties()));

    public static final DeferredItem<HatStandItem> TALL_HAT_STAND = ITEMS.register(
            "tall_hat_stand", () -> new HatStandItem(ModBlocks.TALL_HAT_STAND.get(), new Item.Properties()));

    public static final DeferredItem<StandingAndWallBlockItem> DUMMY_HEAD = ITEMS.register(
            "dummy_head", () -> new StandingAndWallBlockItem(ModBlocks.DUMMY_HEAD.get(), ModBlocks.DUMMY_WALL_HEAD.get(),
                    new Item.Properties(), Direction.DOWN));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> SKULL_CAP_MATERIAL = ARMOR_MATERIALS.register(
            "skull_cap", () -> {
                ArmorMaterial leather = ArmorMaterials.LEATHER.value();
                EnumMap<ArmorItem.Type, Integer> defense = new EnumMap<>(ArmorItem.Type.class);
                for (ArmorItem.Type type : ArmorItem.Type.values()) defense.put(type, 0);
                return new ArmorMaterial(defense, leather.enchantmentValue(), leather.equipSound(),
                        leather.repairIngredient(), List.of(new ArmorMaterial.Layer(SuitYourself.id("skull_cap"))),
                        0.0F, 0.0F);
            });

    public static final DeferredItem<ArmorItem> SKULL_CAP = ITEMS.register(
            "skull_cap", () -> new ArmorItem(SKULL_CAP_MATERIAL, ArmorItem.Type.HELMET,
                    new Item.Properties().stacksTo(1)) {
                @Override
                public ItemAttributeModifiers getDefaultAttributeModifiers() {
                    return ItemAttributeModifiers.EMPTY;
                }
            });

    private ModItems() {}
}
