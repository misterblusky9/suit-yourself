package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.build.Sight;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModDataComponents {
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, SuitYourself.MOD_ID);

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> SKIN_LAYER =
            COMPONENTS.registerComponentType("skin_layer", builder -> builder
                    .persistent(Codec.intRange(0, 2))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<HatStandBlockEntity.NameEgg>> NAME_EGG =
            COMPONENTS.registerComponentType("name_egg", builder -> builder
                    .persistent(HatStandBlockEntity.NameEgg.CODEC)
                    .networkSynchronized(HatStandBlockEntity.NameEgg.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> HEADWEAR_LAYER =
            COMPONENTS.registerComponentType("headwear_layer", builder -> builder
                    .persistent(Codec.intRange(0, 2))
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> HAT_SPIN =
            COMPONENTS.registerComponentType("hat_spin", builder -> builder
                    .persistent(Codec.INT)
                    .networkSynchronized(ByteBufCodecs.VAR_INT));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> FIRST_PERSON_RENDERED =
            COMPONENTS.registerComponentType("first_person_rendered", builder -> builder
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Boolean>> CUSTOM_SPRITE =
            COMPONENTS.registerComponentType("custom_sprite", builder -> builder
                    .persistent(Codec.BOOL)
                    .networkSynchronized(ByteBufCodecs.BOOL));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> WOOD =
            COMPONENTS.registerComponentType("wood", builder -> builder
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ResourceLocation>> WOOL =
            COMPONENTS.registerComponentType("wool", builder -> builder
                    .persistent(ResourceLocation.CODEC)
                    .networkSynchronized(ResourceLocation.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> TRIGGER_LINK =
            COMPONENTS.registerComponentType("trigger_link", builder -> builder
                    .persistent(CustomData.CODEC)
                    .networkSynchronized(CustomData.STREAM_CODEC));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Sight>> SIGHT =
            COMPONENTS.registerComponentType("sight", builder -> builder
                    .persistent(Sight.CODEC)
                    .networkSynchronized(Sight.STREAM_CODEC));

    private ModDataComponents() {}
}
