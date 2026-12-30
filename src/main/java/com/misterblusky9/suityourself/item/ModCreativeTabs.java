package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.SuitYourself;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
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
                        output.accept(ModItems.MANNEQUIN.get());
                        output.accept(ModItems.BLUEPRINTING_TABLE.get());
                        output.accept(ModItems.SKULL_CAP.get());
                        output.accept(ModItems.FLIGHT_HARNESS.get());
                        output.accept(ModItems.PHYSICS_HARNESS.get());
                        output.accept(ModItems.DUMMY_HEAD.get());
                        output.accept(ModItems.WRENCH.get());
                        output.accept(ModItems.HARD_POINT.get());
                        ItemStack tool = new ItemStack(ModItems.TOOL_HANDLE.get());
                        tool.set(ModDataComponents.WOOL.get(), ResourceLocation.withDefaultNamespace("red_wool"));
                        output.accept(tool);
                        output.accept(ModItems.SHIELD_HANDLE.get());
                        output.accept(ModItems.PIE_TIN.get());
                        output.accept(ModItems.GUN_HANDLE.get());
                        output.accept(ModItems.ANDESITE_SCOPE.get());
                        output.accept(ModItems.BRASS_SCOPE.get());
                    })
                    .withTabFactory(SuitTab::new)
                    .build());

    private static final class SuitTab extends CreativeModeTab {
        private static final boolean IN_POCKET_TAB = ModList.get().isLoaded("pocket");

        private SuitTab(Builder builder) {
            super(builder);
        }

        @Override
        public boolean shouldDisplay() {
            return !IN_POCKET_TAB && super.shouldDisplay();
        }
    }

    private ModCreativeTabs() {}
}
