package com.misterblusky9.suityourself.compat.pocket.mixin;

import com.misterblusky9.pocket.item.ModCreativeTabs;
import com.misterblusky9.suityourself.compat.pocket.PocketTabSection;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.Set;

@Mixin(value = CreativeModeTab.class, priority = 2000)
public abstract class PocketTabSectionMixin {
    @Shadow
    private Collection<ItemStack> displayItems;

    @Shadow
    private Set<ItemStack> displayItemsSearchTab;

    @Inject(method = "buildContents", at = @At("TAIL"))
    private void suityourself$addSection(CreativeModeTab.ItemDisplayParameters parameters, CallbackInfo info) {
        if (!ModCreativeTabs.MAIN.isBound() || ModCreativeTabs.MAIN.get() != (Object) this) return;
        Collection<ItemStack> ours = PocketTabSection.items(parameters);
        displayItems = PocketTabSection.append(displayItems, ours);
        displayItemsSearchTab.addAll(ours);
    }
}
