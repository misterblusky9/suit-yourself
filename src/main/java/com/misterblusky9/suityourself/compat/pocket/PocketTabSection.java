package com.misterblusky9.suityourself.compat.pocket;

import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.misterblusky9.pocket.client.PocketTabBanner;
import com.misterblusky9.suityourself.SuitYourself;
import com.misterblusky9.suityourself.item.ModCreativeTabs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class PocketTabSection {
    private static final ResourceLocation SPRITE = SuitYourself.id("banner");
    private static final int BACKGROUND = 0xAA1A2550;
    private static final int COLOR = 0xFFF2F6FF;
    private static final int SECONDARY_COLOR = 0xFFA9BEFF;
    private static final int W = 162;
    private static final int H = 18;
    private static final int COLUMNS = 9;
    private static final int ROWS = 5;

    private static int row = -1;

    public static Collection<ItemStack> items(CreativeModeTab.ItemDisplayParameters parameters) {
        ModCreativeTabs.MAIN.get().buildContents(parameters);
        return ModCreativeTabs.MAIN.get().getDisplayItems();
    }

    public static Collection<ItemStack> append(Collection<ItemStack> items, Collection<ItemStack> ours) {
        List<ItemStack> all = new ArrayList<>(items);
        while (all.size() % COLUMNS != 0) all.add(ItemStack.EMPTY);
        row = all.size() / COLUMNS;
        for (int i = 0; i < COLUMNS; i++) all.add(ItemStack.EMPTY);
        all.addAll(ours);
        return all;
    }

    public static void render(CreativeModeInventoryScreen screen, GuiGraphics graphics, int mouseX, int mouseY) {
        int line = row - PocketTabBanner.currentRow;
        if (row < 0 || line < 0 || line >= ROWS) return;

        PoseStack ps = graphics.pose();
        ps.pushPose();
        RenderSystem.enableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        int left = screen.getGuiLeft() + 8;
        int top = screen.getGuiTop() + 17 + line * H;
        ps.translate(left, top, 0.0F);

        setPlaying(mouseX >= left && mouseX < left + W && mouseY >= top && mouseY < top + H);
        graphics.blitSprite(SPRITE, 0, 0, W, H);

        Component text = Component.translatable("itemGroup.suityourself");
        graphics.fill(2, 2, Minecraft.getInstance().font.width(text) + 8, H - 2, BACKGROUND);
        drawText(graphics, text);

        ps.popPose();
        RenderSystem.disableDepthTest();
    }

    private static void drawText(GuiGraphics graphics, Component text) {
        Font font = Minecraft.getInstance().font;
        Window window = Minecraft.getInstance().getWindow();
        float scale = (float) window.getGuiScale();
        graphics.drawString(font, text, 5, 5, SECONDARY_COLOR, true);

        PoseStack ps = graphics.pose();
        ps.pushPose();
        ps.translate(0.0F, 0.0F, 1.0F);
        Matrix4f pose = new Matrix4f(ps.last().pose());
        Vector3f from = pose.transformPosition(new Vector3f(5.0F, 5.0F, 0.0F)).mul(scale);
        Vector3f to = pose.transformPosition(new Vector3f(5.0F + font.width(text), 10.0F, 0.0F)).mul(scale);
        int height = (int) (to.y - from.y);
        RenderSystem.enableScissor((int) from.x, window.getHeight() - (int) from.y - height, (int) (to.x - from.x), height);
        graphics.drawString(font, text, 5, 5, COLOR, false);
        RenderSystem.disableScissor();
        ps.popPose();
    }

    private static void setPlaying(boolean playing) {
        if (((PocketTabBanner.TickerHolder) Minecraft.getInstance().getGuiSprites().getSprite(SPRITE).contents()).pocket$getTicker()
                instanceof PocketTabBanner.PausableTicker ticker) ticker.pocket$setPlaying(playing);
    }

    private PocketTabSection() {}
}
