package com.misterblusky9.suityourself.api;

import com.misterblusky9.suityourself.build.CarriedBuilds;
import com.misterblusky9.suityourself.build.HeadwearFit;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

public final class SuitYourselfApi {
    private static final List<SuitExtension> EXTENSIONS = new CopyOnWriteArrayList<>();
    private static final List<Function<ItemStack, HeadwearFit>> FITS = new CopyOnWriteArrayList<>();

    public static void register(SuitExtension extension) {
        EXTENSIONS.add(extension);
    }

    public static void fit(Function<ItemStack, @Nullable HeadwearFit> fit) {
        FITS.add(fit);
    }

    public static boolean any(Predicate<SuitExtension> test) {
        for (SuitExtension extension : EXTENSIONS) if (test.test(extension)) return true;
        return false;
    }

    public static void each(Consumer<SuitExtension> action) {
        for (SuitExtension extension : EXTENSIONS) action.accept(extension);
    }

    public static boolean wears(LivingEntity wearer, Predicate<BlockState> test) {
        return CarriedBuilds.wears(wearer, test);
    }

    public static @Nullable HeadwearFit fitOf(ItemStack stack) {
        for (Function<ItemStack, HeadwearFit> fit : FITS) {
            HeadwearFit found = fit.apply(stack);
            if (found != null) return found;
        }
        return null;
    }

    private SuitYourselfApi() {}
}
