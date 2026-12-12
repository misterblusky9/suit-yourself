package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.item.ModItems;
import net.minecraft.world.item.component.DyedItemColor;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

public final class FlightHarnessTint {
    public static void register(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tint) -> tint > 0 ? -1 : DyedItemColor.getOrDefault(stack, -6265536),
                ModItems.FLIGHT_HARNESS.get(), ModItems.PHYSICS_HARNESS.get());
    }

    private FlightHarnessTint() {}
}
