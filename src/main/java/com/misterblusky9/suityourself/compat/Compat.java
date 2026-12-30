package com.misterblusky9.suityourself.compat;

import com.misterblusky9.suityourself.compat.accessories.AccessoriesCompat;
import com.misterblusky9.suityourself.compat.create.CreateHats;
import com.misterblusky9.suityourself.compat.create.KeybindLinks;
import com.misterblusky9.suityourself.compat.create.TriggerLinks;
import com.misterblusky9.suityourself.compat.create.SelfSensors;
import com.misterblusky9.suityourself.compat.create.SuitControllers;
import com.misterblusky9.suityourself.compat.createbigcannons.BigCannonBuilds;
import com.misterblusky9.suityourself.compat.curios.CuriosHats;
import com.misterblusky9.suityourself.compat.pocket.PocketHats;
import com.misterblusky9.suityourself.compat.simulated.HandheldDiagrams;
import com.misterblusky9.suityourself.compat.simulated.SimulatedHats;
import com.misterblusky9.suityourself.compat.simulated.live.LiveDiagrams;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;

public final class Compat {
    public static final boolean POCKET = ModList.get().getModContainerById("pocket")
            .map(pocket -> pocket.getModInfo().getVersion().compareTo(new DefaultArtifactVersion("0.40.4")) >= 0)
            .orElse(false);

    public static void register(IEventBus modBus) {
        if (ModList.get().isLoaded("createbigcannons")) BigCannonBuilds.register();
        CreateHats.register();
        SelfSensors.register(modBus);
        KeybindLinks.register(modBus);
        TriggerLinks.register();
        SuitControllers.register(modBus);
        SimulatedHats.register();
        HandheldDiagrams.register(modBus);
        LiveDiagrams.register();
        if (WornHats.CURIOS) CuriosHats.register();
        if (WornHats.ACCESSORIES) AccessoriesCompat.register();
        if (POCKET) PocketHats.register(modBus);
    }

    private Compat() {}
}
