package com.misterblusky9.suityourself.api;

import com.misterblusky9.suityourself.build.HeadwearFit;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

public final class SuitYourselfApi {
    private static final List<HatExtension> EXTENSIONS = new CopyOnWriteArrayList<>();
    private static final List<Function<ItemStack, HeadwearFit>> FITS = new CopyOnWriteArrayList<>();

    public static void register(HatExtension extension) {
        EXTENSIONS.add(extension);
    }

    public static void fit(Function<ItemStack, @Nullable HeadwearFit> fit) {
        FITS.add(fit);
    }

    public static boolean any(Predicate<HatExtension> test) {
        for (HatExtension extension : EXTENSIONS) if (test.test(extension)) return true;
        return false;
    }

    public static void each(Consumer<HatExtension> action) {
        for (HatExtension extension : EXTENSIONS) action.accept(extension);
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
