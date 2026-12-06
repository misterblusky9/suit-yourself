package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.SuitYourself;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModCreativeTabs {
    public static final DeferredRegister<CreativeModeTab> TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, SuitYourself.MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MAIN = TABS.register("main",
            () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.suityourself"))
                    .icon(() -> new ItemStack(ModItems.HAT_STAND.get()))
                    .displayItems((parameters, output) -> {
                        output.accept(ModItems.HAT_STAND.get());
                        output.accept(ModItems.TALL_HAT_STAND.get());
                        output.accept(ModItems.SKULL_CAP.get());
                        output.accept(ModItems.DUMMY_HEAD.get());
                    })
                    .build());

    private ModCreativeTabs() {}
}
