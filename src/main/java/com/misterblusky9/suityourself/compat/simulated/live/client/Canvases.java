package com.misterblusky9.suityourself.compat.simulated.live.client;

import com.misterblusky9.suityourself.compat.simulated.HandheldDiagramClient;
import dev.simulated_team.simulated.content.entities.diagram.screen.DiagramScreen;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import org.jetbrains.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

public final class Canvases {
    private static final long REDRAW_MILLIS = (long) (1000.0F / DiagramScreen.FPS);
    private static final Map<InteractionHand, Canvas> CANVASES = new EnumMap<>(InteractionHand.class);
    private static @Nullable ClientLevel lastLevel;
    private static long frame;
    private static long draws;
    private static boolean drawing;

    private Canvases() {
    }

    public static long draws() {
        return draws;
    }

    @Nullable
    static ResourceLocation picture(InteractionHand hand, int blocks) {
        Canvas canvas = CANVASES.get(hand);
        if (canvas == null) {
            if (drawing) return null;
            CANVASES.put(hand, canvas = new Canvas(blocks));
        }
        if (!drawing) canvas.seenFrame = frame;
        return canvas.drawn ? canvas.texture : null;
    }

    static void drawDue(float partialTick) {
        frame++;
        ClientLevel level = Minecraft.getInstance().level;
        if (level != lastLevel) {
            lastLevel = level;
            CANVASES.values().forEach(Canvas::free);
            CANVASES.clear();
            ClientForces.clear();
            HandheldDiagramClient.clear();
        }
        if (CANVASES.isEmpty()) return;
        long now = Util.getMillis();
        Shot next = null;
        Canvas nextCanvas = null;

        for (Map.Entry<InteractionHand, Canvas> entry : CANVASES.entrySet()) {
            Canvas canvas = entry.getValue();
            if (frame - canvas.seenFrame > 2) {
                canvas.drawn = false;
                continue;
            }
            if (canvas.drawn && now - canvas.drawnAt < REDRAW_MILLIS) continue;
            if (nextCanvas != null && nextCanvas.drawnAt <= canvas.drawnAt) continue;
            Shot shot = Shot.of(entry.getKey());
            if (shot == null) continue;
            next = shot;
            nextCanvas = canvas;
        }
        if (next == null) return;

        drawing = true;
        try {
            nextCanvas.draw(next, partialTick);
        } finally {
            drawing = false;
        }
        draws++;
        nextCanvas.drawnAt = now;
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
    }
}
