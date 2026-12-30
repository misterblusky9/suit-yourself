package com.misterblusky9.suityourself;

import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;

public final class SuitYourselfConfig {
    private static final ModConfigSpec SPEC;
    private static final ModConfigSpec.DoubleValue HAT_SEAT_MIN_WEARER_RATIO;

    private static final ModConfigSpec CLIENT_SPEC;
    private static final ModConfigSpec.BooleanValue SUIT_CAMERA;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("hatSeats");
        HAT_SEAT_MIN_WEARER_RATIO = builder.comment(
                "Smallest a hat's wearer may be relative to anyone riding a seat on that hat. 0.25 means a rider may be at most 4x the wearer's size. 0 means no limit.")
                .defineInRange("minWearerToRiderScale", 0.25D, 0.0D, 1.0D);
        builder.pop();
        SPEC = builder.build();

        ModConfigSpec.Builder client = new ModConfigSpec.Builder();
        client.push("camera");
        SUIT_CAMERA = client.comment(
                "Use the suit camera while wearing built Hard Points or a harness: extra F5 views, scroll to zoom, and a view that rolls with your body. Off keeps the vanilla camera.")
                .define("suitCamera", false);
        client.pop();
        CLIENT_SPEC = client.build();
    }

    public static void register(ModContainer container) {
        container.registerConfig(ModConfig.Type.SERVER, SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, CLIENT_SPEC);
    }

    public static double hatSeatMinWearerRatio() {
        return SPEC.isLoaded() ? HAT_SEAT_MIN_WEARER_RATIO.get() : 0.25D;
    }

    public static boolean suitCamera() {
        return CLIENT_SPEC.isLoaded() && SUIT_CAMERA.get();
    }

    private SuitYourselfConfig() {}
}
