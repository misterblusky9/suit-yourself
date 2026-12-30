package com.misterblusky9.suityourself.compat.create;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

public class KeybindLinkScreen extends Screen {
    private static KeyMapping editing;

    private final BlockPos pos;
    private Button changeButton;
    private Button consumeButton;
    private boolean consume;
    private boolean selecting;
    private boolean hasCollision;
    private InputConstants.Key lastPressedKey = InputConstants.UNKNOWN;
    private InputConstants.Key lastPressedModifier = InputConstants.UNKNOWN;
    private boolean isLastKeyHeldDown;
    private boolean isLastModifierHeldDown;

    public KeybindLinkScreen(BlockPos pos, String modifier, String key, boolean consume) {
        super(KeybindLinks.BLOCK.get().getName());
        this.pos = pos;
        this.consume = consume;
        editing().setKeyModifierAndCode(KeyModifier.valueFromString(modifier), InputConstants.getKey(key));
    }

    private static KeyMapping editing() {
        if (editing == null)
            editing = new KeyMapping("block.suityourself.keybind_link", KeyConflictContext.IN_GAME, KeyModifier.NONE,
                    InputConstants.UNKNOWN, "key.categories.suityourself");
        return editing;
    }

    @Override
    protected void init() {
        changeButton = Button.builder(Component.empty(), button -> {
            selecting = true;
            refresh();
        }).bounds(width / 2 - 77, height / 2 - 10, 75, 20).build();
        addRenderableWidget(changeButton);
        consumeButton = Button.builder(Component.empty(), button -> {
            consume = !consume;
            refreshConsume();
        }).bounds(width / 2 + 2, height / 2 - 10, 75, 20).build();
        addRenderableWidget(consumeButton);
        refreshConsume();
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
                .bounds(width / 2 - 100, height / 2 + 20, 200, 20).build());
        refresh();
    }

    private void refreshConsume() {
        String mode = consume ? "consume" : "passthrough";
        consumeButton.setMessage(Component.translatable("suityourself.keybind_link." + mode));
        consumeButton.setTooltip(Tooltip.create(Component.translatable("suityourself.keybind_link." + mode + ".tooltip")));
    }

    private void refresh() {
        KeyMapping key = editing();
        changeButton.setMessage(key.getTranslatedKeyMessage());
        hasCollision = false;
        MutableComponent conflicts = Component.empty();
        if (!key.isUnbound()) {
            for (KeyMapping mapping : minecraft.options.keyMappings) {
                if (key.same(mapping) || mapping.hasKeyModifierConflict(key)) {
                    if (hasCollision) conflicts.append(", ");
                    hasCollision = true;
                    conflicts.append(mapping.getDisplayName());
                }
            }
        }
        if (hasCollision) {
            changeButton.setMessage(Component.literal("[ ")
                    .append(changeButton.getMessage().copy().withStyle(ChatFormatting.WHITE))
                    .append(" ]")
                    .withStyle(ChatFormatting.RED));
            changeButton.setTooltip(Tooltip.create(Component.translatable("controls.keybinds.duplicateKeybinds", conflicts)));
        } else {
            changeButton.setTooltip(null);
        }
        if (selecting) {
            changeButton.setMessage(Component.literal("> ")
                    .append(changeButton.getMessage().copy().withStyle(ChatFormatting.WHITE, ChatFormatting.UNDERLINE))
                    .append(" <")
                    .withStyle(ChatFormatting.YELLOW));
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (!selecting) return super.mouseClicked(mouseX, mouseY, button);
        editing().setKey(InputConstants.Type.MOUSE.getOrCreate(button));
        KeyMapping.resetMapping();
        selecting = false;
        refresh();
        return true;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!selecting) return super.keyPressed(keyCode, scanCode, modifiers);
        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        if (lastPressedModifier == InputConstants.UNKNOWN && KeyModifier.isKeyCodeModifier(key)) {
            lastPressedModifier = key;
            isLastModifierHeldDown = true;
        } else {
            lastPressedKey = key;
            isLastKeyHeldDown = true;
        }
        return true;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (!selecting || Minecraft.ON_OSX && scanCode == 63)
            return super.keyReleased(keyCode, scanCode, modifiers);
        KeyMapping editing = editing();
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            editing.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
            lastPressedKey = InputConstants.UNKNOWN;
            lastPressedModifier = InputConstants.UNKNOWN;
            isLastKeyHeldDown = false;
            isLastModifierHeldDown = false;
        } else {
            InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
            if (lastPressedKey.equals(key)) isLastKeyHeldDown = false;
            else if (lastPressedModifier.equals(key)) isLastModifierHeldDown = false;
            if (isLastKeyHeldDown || isLastModifierHeldDown) return true;
            if (!lastPressedKey.equals(InputConstants.UNKNOWN))
                editing.setKeyModifierAndCode(KeyModifier.getKeyModifier(lastPressedModifier), lastPressedKey);
            else
                editing.setKeyModifierAndCode(KeyModifier.NONE, lastPressedModifier);
            lastPressedKey = InputConstants.UNKNOWN;
            lastPressedModifier = InputConstants.UNKNOWN;
        }
        selecting = false;
        refresh();
        return true;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, height / 2 - 30, 0xFFFFFF);
        if (hasCollision)
            graphics.fill(changeButton.getX() - 6, changeButton.getY() + 1, changeButton.getX() - 3, changeButton.getY() + 21, 0xFFFF0000);
    }

    @Override
    public void removed() {
        KeyMapping key = editing();
        PacketDistributor.sendToServer(new KeybindLinkPayloads.Bind(pos, key.getKeyModifier().name(), key.getKey().getName(), consume));
        key.setKeyModifierAndCode(KeyModifier.NONE, InputConstants.UNKNOWN);
        KeyMapping.resetMapping();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
