package com.misterblusky9.suityourself.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.misterblusky9.suityourself.client.MapHeldHandles;
import com.misterblusky9.suityourself.compat.simulated.HandheldDiagrams;
import com.misterblusky9.suityourself.compat.simulated.live.client.LiveFace;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ItemInHandRenderer.class)
public abstract class MapHeldHandleMixin {
    @ModifyExpressionValue(method = "renderArmWithItem",
            at = @At(value = "CONSTANT", args = "classValue=net/minecraft/world/item/MapItem"))
    private boolean suityourself$holdLikeMap(boolean map, @Local(argsOnly = true) ItemStack stack) {
        return map || MapHeldHandles.is(stack) || stack.is(HandheldDiagrams.ITEM.get());
    }

    @WrapOperation(method = {"renderOneHandedMap", "renderTwoHandedMap"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/ItemInHandRenderer;renderMap(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;ILnet/minecraft/world/item/ItemStack;)V"))
    private void suityourself$drawHandle(ItemInHandRenderer renderer, PoseStack pose, MultiBufferSource buffers, int light,
                                         ItemStack stack, Operation<Void> original) {
        if (MapHeldHandles.is(stack)) MapHeldHandles.render(pose, buffers, light, stack);
        else if (stack.is(HandheldDiagrams.ITEM.get())) LiveFace.renderHeld(suityourself$handOf(stack), pose, buffers, light);
        else original.call(renderer, pose, buffers, light, stack);
    }

    @Unique
    private static InteractionHand suityourself$handOf(ItemStack stack) {
        Player player = Minecraft.getInstance().player;
        return player != null && player.getOffhandItem() == stack && player.getMainHandItem() != stack
                ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }
}
