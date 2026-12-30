package com.misterblusky9.suityourself.compat.create;

import com.misterblusky9.suityourself.block.MannequinBlockEntity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PoseDriverScreen extends Screen {
    private static final int LABEL_WIDTH = 70;
    private static final int BAR_WIDTH = 230;
    private static final int WIDTH = LABEL_WIDTH + BAR_WIDTH;
    private static final int ROW = 24;
    private static final int BUTTON_HEIGHT = 20;
    private static final int SEGMENT_GAP = 2;
    private static final int[] PARTS = {MannequinBlockEntity.LEFT_ARM, MannequinBlockEntity.RIGHT_ARM,
            MannequinBlockEntity.LEFT_LEG, MannequinBlockEntity.RIGHT_LEG, MannequinBlockEntity.TORSO};
    private static final String[] NAMES = {"left_arm", "right_arm", "left_leg", "right_leg", "torso"};
    private final PoseDriverBlockEntity driver;
    private final Button[] buttons = new Button[PARTS.length];
    private Button frameButton, transitionButton;

    private PoseDriverScreen(PoseDriverBlockEntity driver) {
        super(driver.getBlockState().getBlock().getName());
        this.driver = driver;
    }

    public static void open(BlockPos pos) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level != null && minecraft.level.getBlockEntity(pos) instanceof PoseDriverBlockEntity driver)
            minecraft.setScreen(new PoseDriverScreen(driver));
    }

    private Component partName(int index) {
        return Component.translatable("suityourself.pose_driver." + NAMES[index]);
    }

    private Component message(int index) {
        return Component.translatable(driver.hasPose(PARTS[index])
                ? "suityourself.pose_driver.stored" : "suityourself.pose_driver.empty");
    }

    private Component frameMessage() {
        return Component.translatable("suityourself.pose_driver.frame."
                + driver.torsoFrame().name().toLowerCase(java.util.Locale.ROOT));
    }

    private int left() { return (width - WIDTH) / 2; }

    private int top() { return (height - ROW * (PARTS.length + 1)) / 2; }

    @Override
    protected void init() {
        int x = left() + LABEL_WIDTH;
        int y = top();
        int frameWidth = BAR_WIDTH / 3;
        int poseWidth = BAR_WIDTH - frameWidth - SEGMENT_GAP;
        for (int i = 0; i < PARTS.length; i++) {
            int part = PARTS[i];
            boolean torso = part == MannequinBlockEntity.TORSO;
            int rowY = y + i * ROW;
            buttons[i] = addRenderableWidget(Button.builder(message(i), button ->
                    PacketDistributor.sendToServer(new PoseDriverPayload(driver.getBlockPos(), part)))
                    .bounds(x, rowY, torso ? poseWidth : BAR_WIDTH, BUTTON_HEIGHT).build());
            buttons[i].setTooltip(Tooltip.create(partName(i)));
            if (torso) {
                frameButton = addRenderableWidget(Button.builder(frameMessage(), button ->
                        PacketDistributor.sendToServer(new PoseDriverPayload(driver.getBlockPos(), PoseDriverPayload.CYCLE_TORSO_FRAME)))
                        .bounds(x + poseWidth + SEGMENT_GAP, rowY, frameWidth, BUTTON_HEIGHT).build());
            }
        }
        transitionButton = addRenderableWidget(Button.builder(transitionMessage(), button ->
                PacketDistributor.sendToServer(new PoseDriverPayload(driver.getBlockPos(), PoseDriverPayload.CYCLE_TRANSITION)))
                .bounds(x, y + PARTS.length * ROW, BAR_WIDTH, BUTTON_HEIGHT).build());
    }

    private Component transitionMessage() {
        return Component.translatable("suityourself.pose_driver.transition_value", driver.transitionTicks());
    }

    @Override
    public void tick() {
        if (driver.isRemoved()) { onClose(); return; }
        for (int i = 0; i < PARTS.length; i++) if (buttons[i] != null) buttons[i].setMessage(i == 4 && !driver.torsoFrame().requiresRecording()
                ? Component.translatable("suityourself.pose_driver.preset") : message(i));
        if (frameButton != null) frameButton.setMessage(frameMessage());
        if (buttons[4] != null) buttons[4].active = driver.torsoFrame().requiresRecording();
        if (transitionButton != null) transitionButton.setMessage(transitionMessage());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, top() - 20, 0xFFFFFF);
        for (int i = 0; i < PARTS.length; i++) {
            int textY = top() + i * ROW + (BUTTON_HEIGHT - font.lineHeight) / 2;
            graphics.drawString(font, partName(i), left(), textY, 0xFFFFFF);
        }
        graphics.drawString(font, Component.translatable("suityourself.pose_driver.transition"), left(),
                top() + PARTS.length * ROW + (BUTTON_HEIGHT - font.lineHeight) / 2, 0xFFFFFF);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
