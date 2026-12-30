package com.misterblusky9.suityourself.client;

import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.build.TriggerFrequency;
import com.misterblusky9.suityourself.menu.BlueprintingTableMenu;
import com.misterblusky9.suityourself.menu.ModMenus;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

import java.util.List;

public final class BlueprintingTableScreen extends AbstractContainerScreen<BlueprintingTableMenu> {
    private static final ResourceLocation BACKGROUND = SuitYourself.id("textures/gui/blueprinting_table.png");
    private static final int TEXT = 0x404040;
    private static final int KEYBINDS_Y = 135;
    private static final int KEYBINDS_V = 140;
    private static final int ROW = 23;
    private static final int LAST_ROW_V = KEYBINDS_V + 4;
    private static final int LAST_ROW = 22;
    private static final int KEYBINDS_HEIGHT = 26;
    private Button cycle;

    public BlueprintingTableScreen(BlueprintingTableMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageHeight = 133;
        inventoryLabelY = imageHeight - 94;
    }

    public static void register(RegisterMenuScreensEvent event) {
        event.register(ModMenus.BLUEPRINTING_TABLE.get(), BlueprintingTableScreen::new);
    }

    @Override
    protected void init() {
        super.init();
        cycle = addRenderableWidget(Button.builder(menu.transform().label(), button ->
                        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, BlueprintingTableMenu.CYCLE))
                .bounds(leftPos + 51, topPos + 18, 100, 20).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        cycle.setMessage(menu.transform().label());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (menu.getCarried().isEmpty() && BlueprintingTableMenu.isLink(hoveredSlot) && !hoveredSlot.hasItem())
            graphics.renderComponentTooltip(font, List.of(
                    Component.translatable("suityourself.blueprinting_table.link"),
                    Component.translatable(BlueprintingTableMenu.isUseLink(hoveredSlot)
                            ? "suityourself.blueprinting_table.use_link.tooltip"
                            : "suityourself.blueprinting_table.link.tooltip").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        super.renderLabels(graphics, mouseX, mouseY);
        if (menu.hasTrigger()) label(graphics, Component.translatable("suityourself.blueprinting_table.trigger",
                minecraft.options.keyAttack.getTranslatedKeyMessage()), 0);
        if (menu.hasUse()) label(graphics, Component.translatable("suityourself.blueprinting_table.use",
                minecraft.options.keyUse.getTranslatedKeyMessage()), menu.linkRows() - 1);
    }

    private void label(GuiGraphics graphics, Component text, int row) {
        graphics.drawString(font, font.substrByWidth(text, BlueprintingTableMenu.LINK_X - 4 - titleLabelX).getString(),
                titleLabelX, BlueprintingTableMenu.LINK_Y + 4 + row * BlueprintingTableMenu.LINK_ROW, TEXT, false);
    }

    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top, int button) {
        return super.hasClickedOutside(mouseX, mouseY, left, top, button) && !(menu.linkRows() > 0 && mouseX >= left
                && mouseX < left + imageWidth && mouseY >= top + KEYBINDS_Y && mouseY < top + KEYBINDS_Y + (menu.linkRows() > 1 ? ROW + LAST_ROW : KEYBINDS_HEIGHT));
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        graphics.blit(BACKGROUND, leftPos, topPos, 0, 0, imageWidth, imageHeight);
        if (menu.linkRows() == 0) return;
        graphics.blit(BACKGROUND, leftPos, topPos + KEYBINDS_Y, 0, KEYBINDS_V, imageWidth, menu.linkRows() > 1 ? ROW : KEYBINDS_HEIGHT);
        if (menu.linkRows() > 1) graphics.blit(BACKGROUND, leftPos, topPos + KEYBINDS_Y + ROW, 0, LAST_ROW_V, imageWidth, LAST_ROW);
    }
}
