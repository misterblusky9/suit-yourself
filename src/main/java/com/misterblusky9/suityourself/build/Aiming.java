package com.misterblusky9.suityourself.build;

import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

import java.util.Map;
import java.util.WeakHashMap;

public record Aiming(HumanoidArm arm, Sight sight, double amount) {
    private static final double STEP = 1.0 / 5.0;
    private static final Map<LivingEntity, Raise> RAISES = new WeakHashMap<>();
    private static final Map<LivingEntity, Raise> CLIENT_RAISES = new WeakHashMap<>();

    private record Raise(InteractionHand hand, Sight sight, double before, double now) {}

    private static Map<LivingEntity, Raise> raises(LivingEntity entity) {
        return entity.level().isClientSide ? CLIENT_RAISES : RAISES;
    }

    static @Nullable Sight sight(LivingEntity entity) {
        return entity.isUsingItem() ? Sight.of(entity.getUseItem()) : null;
    }

    public static void tick(LivingEntity entity) {
        Map<LivingEntity, Raise> raises = raises(entity);
        Raise raise = raises.get(entity);
        Sight sight = sight(entity);
        if (sight != null) {
            InteractionHand hand = entity.getUsedItemHand();
            double from = raise == null || raise.hand() != hand ? 0.0 : raise.now();
            raises.put(entity, new Raise(hand, sight, from, Math.min(1.0, from + STEP)));
        } else if (raise != null) {
            if (raise.now() <= 0.0 || Sight.of(entity.getItemInHand(raise.hand())) == null) raises.remove(entity);
            else raises.put(entity, new Raise(raise.hand(), raise.sight(), raise.now(), Math.max(0.0, raise.now() - STEP)));
        }
    }

    public static @Nullable Aiming of(LivingEntity entity, float partialTick) {
        Raise raise = raises(entity).get(entity);
        if (raise == null) return null;
        double amount = Mth.smoothstep(Mth.lerp(partialTick, raise.before(), raise.now()));
        if (amount <= 0.0) return null;
        HumanoidArm arm = raise.hand() == InteractionHand.MAIN_HAND ? entity.getMainArm() : entity.getMainArm().getOpposite();
        return new Aiming(arm, raise.sight(), amount);
    }
}
