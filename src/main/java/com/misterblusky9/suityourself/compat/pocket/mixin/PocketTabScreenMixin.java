package com.misterblusky9.suityourself.compat.pocket.mixin;

import com.misterblusky9.pocket.item.ModCreativeTabs;
import com.misterblusky9.suityourself.compat.pocket.PocketTabSection;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(CreativeModeInventoryScreen.class)
public abstract class PocketTabScreenMixin {
    @Shadow
    private static CreativeModeTab selectedTab;

    @Inject(method = "render", at = @At("TAIL"))
    private void suityourself$drawBanner(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo info) {
        if (ModCreativeTabs.MAIN.isBound() && selectedTab == ModCreativeTabs.MAIN.get()) {
            PocketTabSection.render((CreativeModeInventoryScreen) (Object) this, graphics, mouseX, mouseY);
        }
    }
}
