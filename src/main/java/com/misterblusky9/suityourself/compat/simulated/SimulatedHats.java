package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.suityourself.api.SuitSound;
import dev.simulated_team.simulated.index.SimSoundEvents;
import net.neoforged.neoforge.common.NeoForge;

public final class SimulatedHats {
    public static void register() {
        SuitSound.START.use(SimSoundEvents.SIMULATED_CONTRAPTION_MOVES::event);
        SuitSound.STOP.use(SimSoundEvents.SIMULATED_CONTRAPTION_STOPS::event);
        NeoForge.EVENT_BUS.addListener(HardPointDiagrams::onAttack);
    }

    private SimulatedHats() {}
}
