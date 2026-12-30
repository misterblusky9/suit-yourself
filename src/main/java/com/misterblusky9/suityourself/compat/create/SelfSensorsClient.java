package com.misterblusky9.suityourself.compat.create;

import com.simibubi.create.api.behaviour.display.DisplayTarget;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkContext;
import com.simibubi.create.content.redstone.displayLink.DisplayLinkScreen;
import com.simibubi.create.content.redstone.displayLink.LinkBulbRenderer;
import com.simibubi.create.content.redstone.displayLink.target.DisplayTargetStats;
import net.createmod.catnip.gui.ScreenOpener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

import java.util.List;

public final class SelfSensorsClient {
    public static final DisplayTarget REDSTONE = new DisplayTarget() {
        @Override
        public void acceptText(int line, List<MutableComponent> text, DisplayLinkContext context) {}

        @Override
        public DisplayTargetStats provideStats(DisplayLinkContext context) {
            return new DisplayTargetStats(1, 1, this);
        }

        @Override
        public Component getLineOptionText(int line) {
            return Component.translatable("suityourself.self_sensor.redstone_signal");
        }
    };

    public static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers event) ->
                event.registerBlockEntityRenderer(SelfSensors.BLOCK_ENTITY.get(), LinkBulbRenderer::new));
    }

    static void open(SelfSensorBlockEntity blockEntity, Player player) {
        if (player instanceof LocalPlayer) ScreenOpener.open(new DisplayLinkScreen(blockEntity));
    }

    private SelfSensorsClient() {}
}
