package com.misterblusky9.suityourself.compat.simulated;

import com.misterblusky9.suityourself.api.SuitSound;
import dev.simulated_team.simulated.index.SimSoundEvents;

public final class SimulatedHats {
    public static void register() {
        SuitSound.START.use(SimSoundEvents.SIMULATED_CONTRAPTION_MOVES::event);
        SuitSound.STOP.use(SimSoundEvents.SIMULATED_CONTRAPTION_STOPS::event);
    }

    private SimulatedHats() {}
}
