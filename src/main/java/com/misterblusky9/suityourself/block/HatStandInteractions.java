package com.misterblusky9.suityourself.block;

import com.misterblusky9.suityourself.build.HatDummyBlock;
import com.misterblusky9.suityourself.api.SuitYourselfApi;
import com.misterblusky9.suityourself.build.BuildHostBlockEntity;
import com.misterblusky9.suityourself.build.PieceKind;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.item.ModDataComponents;
import dev.ryanhcode.sable.Sable;
import com.misterblusky9.suityourself.build.BuildSites;
import dev.ryanhcode.sable.sublevel.ServerSubLevel;
import dev.ryanhcode.sable.sublevel.SubLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.Nullable;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.TriState;
import net.minecraft.world.inventory.ClickAction;
import net.neoforged.neoforge.event.AnvilUpdateEvent;
import net.neoforged.neoforge.event.ItemStackedOnOtherEvent;
import net.neoforged.neoforge.event.entity.player.AnvilRepairEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

public final class HatStandInteractions {
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockState state = level.getBlockState(event.getPos());
        if (state.getBlock() instanceof HatStandBlock) {
            if (event.getItemStack().getItem() instanceof BlockItem) event.setUseItem(TriState.FALSE);
            return;
        }
        if (event.getHand() == InteractionHand.MAIN_HAND && (BlueprintingTableBlock.picksUp(level, event.getPos(), event.getEntity())
                || PieTinBlock.picksUp(level, event.getPos(), event.getEntity())))
            event.setUseBlock(TriState.TRUE);
        ItemStack stack = event.getItemStack();
        PieceKind kind = PieceKind.of(stack);
        if (kind == null || kind.held()
                || stack.getItem() instanceof BlockItem && !Pieces.any(stack)) return;
        SubLevel subLevel = Sable.HELPER.getContaining(level, event.getPos());
        if (subLevel == null || !HatDummyBlock.isDummy(level.getBlockState(subLevel.getPlot().getCenterBlock()))) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        if (HatDummyBlock.isDummy(event.getLevel().getBlockState(event.getPos()))) event.setCanceled(true);
    }

    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if (!player.isCreative() || !BuildHostBlockEntity.hasHat(stack)) return;
        EquipmentSlot slot = player.getEquipmentSlotForItem(stack);
        if (!slot.isArmor() || !player.canUseSlot(slot)) return;
        ItemStack worn = player.getItemBySlot(slot);
        player.setItemSlot(slot, stack.copyAndClear());
        player.setItemInHand(event.getHand(), worn);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
    }

    public static void onStackedOnOther(ItemStackedOnOtherEvent event) {
        ItemStack hat = event.getStackedOnItem();
        if (event.getClickAction() != ClickAction.SECONDARY || !event.getCarriedItem().isEmpty()
                || HatStandBlockEntity.NameEgg.of(hat) != HatStandBlockEntity.NameEgg.SPIN) return;
        HatStandBlockEntity.cycleSpin(hat);
        event.getSlot().setChanged();
        event.setCanceled(true);
    }

    public static void onAnvilUpdate(AnvilUpdateEvent event) {
        ItemStack hat = event.getLeft();
        ItemStack target = event.getRight();
        if (!transfersHat(hat, target)) return;
        ItemStack result = Pieces.withMountsOf(hat, HatStandBlock.isHeadwear(hat) && BuildHostBlockEntity.token(hat) != null
                ? BuildHostBlockEntity.withHatOf(hat, target) : target);
        copyLayer(ModDataComponents.SKIN_LAYER.get(), hat, result);
        copyLayer(ModDataComponents.HEADWEAR_LAYER.get(), hat, result);
        if (HatStandBlockEntity.firstPersonRendered(hat)) result.set(ModDataComponents.FIRST_PERSON_RENDERED.get(), true);
        else result.remove(ModDataComponents.FIRST_PERSON_RENDERED.get());
        if (hat.getOrDefault(ModDataComponents.CUSTOM_SPRITE.get(), true)) result.remove(ModDataComponents.CUSTOM_SPRITE.get());
        else result.set(ModDataComponents.CUSTOM_SPRITE.get(), false);
        event.setOutput(result);
        event.setCost(1);
        event.setMaterialCost(1);
    }

    public static void onAnvilTake(AnvilRepairEvent event) {
        Player player = event.getEntity();
        ItemStack hat = event.getLeft();
        if (player.level().isClientSide || !transfersHat(hat, event.getRight())) return;
        ItemStack stripped = BuildHostBlockEntity.plain(hat);
        Pieces.dropMounts(stripped);
        stripped.remove(ModDataComponents.SKIN_LAYER.get());
        stripped.remove(ModDataComponents.HEADWEAR_LAYER.get());
        stripped.remove(ModDataComponents.FIRST_PERSON_RENDERED.get());
        stripped.remove(ModDataComponents.HAT_SPIN.get());
        stripped.remove(ModDataComponents.CUSTOM_SPRITE.get());
        if (!player.getInventory().add(stripped)) player.drop(stripped, false);
    }

    private static boolean transfersHat(ItemStack hat, ItemStack target) {
        if (hat.getCount() != 1 || SuitYourselfApi.any(extension -> extension.sealed(hat))) return false;
        PieceKind kind = PieceKind.of(hat);
        boolean mounts = (kind == PieceKind.HEAD || kind == PieceKind.CHEST || kind == PieceKind.LEGS
                || kind == PieceKind.FEET) && !Pieces.mounts(hat).isEmpty();
        boolean built = HatStandBlock.isHeadwear(hat) && BuildHostBlockEntity.token(hat) != null;
        if (!mounts && !built) return false;
        if (built && (!HatStandBlock.isHeadwear(target) || BuildHostBlockEntity.token(target) != null)) return false;
        return !mounts || PieceKind.of(target) == kind && Pieces.mounts(target).isEmpty();
    }

    private static void copyLayer(DataComponentType<Integer> type, ItemStack from, ItemStack to) {
        int layer = from.getOrDefault(type, 0);
        if (layer == 0) to.remove(type);
        else to.set(type, layer);
    }

    private HatStandInteractions() {}
}
