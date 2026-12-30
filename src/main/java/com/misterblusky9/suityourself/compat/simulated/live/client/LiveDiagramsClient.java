package com.misterblusky9.suityourself.compat.simulated.live.client;

import com.misterblusky9.suityourself.client.HatRendering;
import foundry.veil.forge.event.ForgeVeilAddShaderProcessorsEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;

public final class LiveDiagramsClient {
    public static void register(IEventBus modBus) {
        LiveFace.registerModels();
        modBus.addListener((ForgeVeilAddShaderProcessorsEvent event) -> event.addPreprocessor(new SquareDiagramShader(), false));
        NeoForge.EVENT_BUS.addListener((RenderFrameEvent.Post event) -> Canvases.drawDue(event.getPartialTick().getGameTimeDeltaPartialTick(true)));
        NeoForge.EVENT_BUS.addListener((RenderNameTagEvent event) -> {
            if (HatRendering.buildsHidden) event.setCanRender(TriState.FALSE);
        });
    }

    private LiveDiagramsClient() {}
}
