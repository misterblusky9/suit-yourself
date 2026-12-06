package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.suityourself.api.HatSound;
import dev.simulated_team.simulated.index.SimSoundEvents;

public final class SimulatedHats {
    public static void register() {
        HatSound.START.use(SimSoundEvents.SIMULATED_CONTRAPTION_MOVES::event);
        HatSound.STOP.use(SimSoundEvents.SIMULATED_CONTRAPTION_STOPS::event);
    }

    private SimulatedHats() {}
}
