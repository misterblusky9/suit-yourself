package com.misterblusky9.suityourself.flight;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

@Mod("suityourself_flight")
public final class SuitYourselfFlight {
    public SuitYourselfFlight(IEventBus modBus) {
        FlightLog.reset();
        modBus.addListener((RegisterGameTestsEvent event) -> {
            event.register(FlightTests.class);
            event.register(HardPointBearingTests.class);
            event.register(WornContraptionTests.class);
            event.register(WornUnloadTests.class);
        });
    }
}
