package com.misterblusky9.suityourself.item;

import com.misterblusky9.suityourself.build.Handle;
import com.misterblusky9.suityourself.build.Pieces;
import com.misterblusky9.suityourself.build.Sight;
import com.misterblusky9.suityourself.build.Triggers;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Consumer;

public class HandleItem extends HeldBuildItem {
    private static final int RAISE_TICKS = 72000;
    private final Handle handle;

    public HandleItem(Handle handle, Properties properties) {
        super(properties);
        this.handle = handle;
    }

    public Handle handle() {
        return handle;
    }

    @Override
    public boolean onEntitySwing(ItemStack stack, LivingEntity entity, InteractionHand hand) {
        return handle.aimed();
    }

    @Override
    public void verifyComponentsAfterLoad(ItemStack stack) {
        if (stack.has(DataComponents.CUSTOM_DATA)) Pieces.splitToolHardPoint(stack);
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return handle.shields() ? UseAnim.BLOCK : super.getUseAnimation(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return handle.shields() || handle.aimed() ? RAISE_TICKS : super.getUseDuration(stack, entity);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (!handle.shields() && Sight.of(player.getItemInHand(hand)) == null) return super.use(level, player, hand);
        player.startUsingItem(hand);
        if (scoped(player.getItemInHand(hand))) player.playSound(SoundEvents.SPYGLASS_USE, 1.0F, 1.0F);
        if (handle.shields() && player instanceof ServerPlayer server) Triggers.raise(server, hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int left) {
        if (scoped(stack)) entity.playSound(SoundEvents.SPYGLASS_STOP_USING, 1.0F, 1.0F);
        super.releaseUsing(stack, level, entity, left);
    }

    @Override
    public boolean canPerformAction(ItemStack stack, ItemAbility ability) {
        return ability == ItemAbilities.SPYGLASS_SCOPE ? scoped(stack) : super.canPerformAction(stack, ability);
    }

    private static boolean scoped(ItemStack stack) {
        Sight sight = Sight.of(stack);
        return sight != null && sight.scoped();
    }

    @Override
    @OnlyIn(Dist.CLIENT)
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new IClientItemExtensions() {
            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
                return HumanoidModel.ArmPose.ITEM;
            }
        });
    }
}
