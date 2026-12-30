package com.misterblusky9.suityourself.compat.simulated.live;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.network.ModNetwork;
import net.minecraft.resources.ResourceLocation;

public final class LiveDiagrams {
    public static void register() {
        ModNetwork.extra(ShipForces::register);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(SuitYourself.MOD_ID, path);
    }

    private LiveDiagrams() {}
}
