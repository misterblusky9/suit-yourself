package com.misterblusky9.suityourself.menu;

import com.misterblusky9.suityourself.SuitYourself;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModMenus {
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, SuitYourself.MOD_ID);

    public static final DeferredHolder<MenuType<?>, MenuType<BlueprintingTableMenu>> BLUEPRINTING_TABLE =
            MENUS.register("blueprinting_table",
                    () -> new MenuType<>(BlueprintingTableMenu::new, FeatureFlags.VANILLA_SET));

    private ModMenus() {}
}
