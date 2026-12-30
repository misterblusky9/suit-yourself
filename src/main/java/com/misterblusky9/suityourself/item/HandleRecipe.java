package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.Pieces;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class HandleRecipe extends ShapelessRecipe {
    public static final TagKey<Item> WOOD = TagKey.create(Registries.ITEM, SuitYourself.id("handle_wood"));
    public static final TagKey<Item> GLUE_TOOLS = TagKey.create(Registries.ITEM, SuitYourself.id("handle_glue_tools"));

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<HandleRecipe>> SERIALIZER =
            HatStandRecipe.SERIALIZERS.register("handle", () -> new RecipeSerializer<>() {
                private final MapCodec<HandleRecipe> codec =
                        RecipeSerializer.SHAPELESS_RECIPE.codec().xmap(HandleRecipe::new, recipe -> recipe);
                private final StreamCodec<RegistryFriendlyByteBuf, HandleRecipe> streamCodec =
                        RecipeSerializer.SHAPELESS_RECIPE.streamCodec().map(HandleRecipe::new, recipe -> recipe);

                @Override
                public MapCodec<HandleRecipe> codec() {
                    return codec;
                }

                @Override
                public StreamCodec<RegistryFriendlyByteBuf, HandleRecipe> streamCodec() {
                    return streamCodec;
                }
            });

    private HandleRecipe(ShapelessRecipe base) {
        super(base.getGroup(), base.category(), base.getResultItem(null), base.getIngredients());
    }

    public static void init() {}

    @Override
    public boolean matches(CraftingInput input, Level level) {
        for (ItemStack stack : input.items())
            if (stack.getItem() instanceof HandleItem && (Pieces.any(stack) || !Pieces.mounts(stack).isEmpty())) return false;
        return super.matches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack result = super.assemble(input, registries);
        for (ItemStack stack : input.items()) {
            if (stack.getItem() instanceof HandleItem) {
                result = stack.transmuteCopy(result.getItem(), result.getCount());
                result.remove(DataComponents.CUSTOM_DATA);
                result.remove(ModDataComponents.SIGHT.get());
                keep(stack, result, ModDataComponents.WOOD.get());
                keep(stack, result, ModDataComponents.WOOL.get());
            } else if (stack.getItem() instanceof BlockItem block) {
                ResourceLocation id = BuiltInRegistries.BLOCK.getKey(block.getBlock());
                if (stack.is(ItemTags.WOOL)) result.set(ModDataComponents.WOOL.get(), id);
                else if (stack.is(WOOD)) result.set(ModDataComponents.WOOD.get(), id);
            }
        }
        return result;
    }

    private static void keep(ItemStack from, ItemStack to, DataComponentType<ResourceLocation> type) {
        ResourceLocation id = from.get(type);
        if (id != null) to.set(type, id);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        NonNullList<ItemStack> left = super.getRemainingItems(input);
        for (int slot = 0; slot < input.size(); slot++) {
            ItemStack stack = input.getItem(slot);
            if (!stack.is(GLUE_TOOLS)) continue;
            ItemStack glue = stack.copyWithCount(1);
            if (glue.isDamageableItem()) {
                if (glue.getDamageValue() + 1 >= glue.getMaxDamage()) glue = ItemStack.EMPTY;
                else glue.setDamageValue(glue.getDamageValue() + 1);
            }
            left.set(slot, glue);
        }
        return left;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return SERIALIZER.get();
    }
}
