package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.block.ModBlocks;
import com.misterblusky9.suityourself.build.Handle;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.BlockItem;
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

    public static final DeferredItem<MannequinItem> MANNEQUIN = ITEMS.register(
            "mannequin", () -> new MannequinItem(ModBlocks.MANNEQUIN.get(), new Item.Properties()));

    public static final DeferredItem<StandingAndWallBlockItem> DUMMY_HEAD = ITEMS.register(
            "dummy_head", () -> new StandingAndWallBlockItem(ModBlocks.DUMMY_HEAD.get(), ModBlocks.DUMMY_WALL_HEAD.get(),
                    new Item.Properties(), Direction.DOWN));

    public static final DeferredItem<Item> WRENCH = ITEMS.register(
            "wrench", () -> new Item(new Item.Properties().stacksTo(1)));

    public static final DeferredItem<HardPointItem> HARD_POINT = ITEMS.register(
            "hard_point", () -> new HardPointItem(new Item.Properties()));

    public static final DeferredItem<HandleItem> TOOL_HANDLE = handle("tool_handle", Handle.TOOL, "stripped_spruce_log");

    public static final DeferredItem<HandleItem> GUN_HANDLE = handle("gun_handle", Handle.GUN, "spruce_planks");

    public static final DeferredItem<HandleItem> SHIELD_HANDLE = ITEMS.register(
            "shield_handle", () -> new HandleItem(Handle.SHIELD, new Item.Properties().stacksTo(1)));

    public static final DeferredItem<PieTinItem> PIE_TIN = ITEMS.register(
            "pie_tin", () -> new PieTinItem(new Item.Properties().stacksTo(1)));

    private static DeferredItem<HandleItem> handle(String name, Handle handle, String wood) {
        return ITEMS.register(name, () -> new HandleItem(handle, new Item.Properties().stacksTo(1)
                .component(ModDataComponents.WOOD.get(), ResourceLocation.withDefaultNamespace(wood))));
    }

    public static final DeferredItem<BlockItem> BLUEPRINTING_TABLE = ITEMS.register(
            "blueprinting_table", () -> new BlockItem(ModBlocks.BLUEPRINTING_TABLE.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> ANDESITE_SCOPE = ITEMS.register(
            "andesite_scope", () -> new BlockItem(ModBlocks.ANDESITE_SCOPE.get(), new Item.Properties()));

    public static final DeferredItem<BlockItem> BRASS_SCOPE = ITEMS.register(
            "brass_scope", () -> new BlockItem(ModBlocks.BRASS_SCOPE.get(), new Item.Properties()));

    public static final DeferredItem<HeldBuildItem> HELD_BUILD = ITEMS.register(
            "held_build", () -> new HeldBuildItem(new Item.Properties().stacksTo(1)));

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

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> FLIGHT_HARNESS_MATERIAL = ARMOR_MATERIALS.register(
            "flight_harness", () -> {
                ArmorMaterial leather = ArmorMaterials.LEATHER.value();
                return new ArmorMaterial(new EnumMap<>(leather.defense()), leather.enchantmentValue(),
                        leather.equipSound(), leather.repairIngredient(),
                        List.of(new ArmorMaterial.Layer(SuitYourself.id("flight_harness"), "", true),
                                new ArmorMaterial.Layer(SuitYourself.id("flight_harness"), "_overlay", false)),
                        leather.toughness(), leather.knockbackResistance());
            });

    public static final DeferredItem<FlightHarnessItem> FLIGHT_HARNESS = ITEMS.register(
            "flight_harness", () -> new FlightHarnessItem(FLIGHT_HARNESS_MATERIAL,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(5))));

    public static final DeferredHolder<ArmorMaterial, ArmorMaterial> PHYSICS_HARNESS_MATERIAL = ARMOR_MATERIALS.register(
            "physics_harness", () -> {
                ArmorMaterial leather = ArmorMaterials.LEATHER.value();
                return new ArmorMaterial(new EnumMap<>(leather.defense()), leather.enchantmentValue(),
                        leather.equipSound(), leather.repairIngredient(),
                        List.of(new ArmorMaterial.Layer(SuitYourself.id("physics_harness"), "", true),
                                new ArmorMaterial.Layer(SuitYourself.id("physics_harness"), "_overlay", false)),
                        leather.toughness(), leather.knockbackResistance());
            });

    public static final DeferredItem<PhysicsHarnessItem> PHYSICS_HARNESS = ITEMS.register(
            "physics_harness", () -> new PhysicsHarnessItem(PHYSICS_HARNESS_MATERIAL,
                    new Item.Properties().durability(ArmorItem.Type.CHESTPLATE.getDurability(5))));

    static {
        ITEMS.addAlias(SuitYourself.id("gun_handle_b"), SuitYourself.id("gun_handle"));
        ITEMS.addAlias(SuitYourself.id("gun_handle_c"), SuitYourself.id("gun_handle"));
        ITEMS.addAlias(SuitYourself.id("pivot_block"), ResourceLocation.withDefaultNamespace("oak_planks"));
    }

    private ModItems() {}
}
