package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.block.HatStandBlockEntity;
import com.misterblusky9.suityourself.network.HatStandTogglesPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.CommonComponents;
import net.neoforged.neoforge.network.PacketDistributor;

public final class HatStandScreen extends Screen {
    private static final int WIDTH = 200;
    private static final int ROW = 24;
    private final BlockPos pos;
    private final HatStandBlockEntity stand;
    private CycleButton<Boolean> headwear;
    private CycleButton<Boolean> firstPerson;

    private HatStandScreen(BlockPos pos, HatStandBlockEntity stand) {
        super(stand.getBlockState().getBlock().getName());
        this.pos = pos;
        this.stand = stand;
    }

    public static void open(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || !(minecraft.level.getBlockEntity(pos) instanceof HatStandBlockEntity stand)) return;
        minecraft.setScreen(new HatStandScreen(pos, stand));
    }

    @Override
    protected void init() {
        int x = (width - WIDTH) / 2;
        int y = height / 2 - ROW - 10;
        headwear = addRenderableWidget(CycleButton.onOffBuilder(stand.isHeadwearShown())
                .create(x, y, WIDTH, 20, Component.translatable("suityourself.hat_stand.show_headwear"),
                        (button, value) -> send()));
        firstPerson = addRenderableWidget(CycleButton.onOffBuilder(stand.isFirstPersonRendered())
                .create(x, y + ROW, WIDTH, 20, Component.translatable("suityourself.hat_stand.first_person"),
                        (button, value) -> send()));
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(x, y + ROW * 2 + 8, WIDTH, 20).build());
    }

    private void send() {
        PacketDistributor.sendToServer(new HatStandTogglesPayload(pos, headwear.getValue(), firstPerson.getValue()));
    }

    @Override
    public void tick() {
        if (stand.isRemoved() || stand.getActivator().isEmpty()) onClose();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - ROW - 30, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
