package com.misterblusky9.suityourself.compat.simulated.mixin;

import dev.simulated_team.simulated.content.entities.diagram.DiagramConfig;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = DiagramScreen.class, remap = false)
public interface DiagramScreenAccessor {
    @Accessor("config")
    void suityourself$setConfig(DiagramConfig config);

    @Accessor("viewportRadius")
    void suityourself$setViewportRadius(float radius);
}
