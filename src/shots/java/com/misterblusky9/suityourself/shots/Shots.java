package com.misterblusky9.suityourself.shots;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;

@Mod(value = "suityourself_shots", dist = Dist.CLIENT)
public final class Shots {
    public Shots() {
        switch (System.getProperty("suityourself.shots", "")) {
            case "mirror" -> new MirrorShots().run();
            case "scopes" -> new ScopeShots().run();
            default -> { }
        }
    }
}
