package com.misterblusky9.suityourself.mixin.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(HumanoidArmorLayer.class)
public interface ArmorLayerModelsAccessor {
    @Accessor("outerModel")
    HumanoidModel<?> suityourself$outerModel();
}
