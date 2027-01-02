package com.moakiee.pigmeecraft.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Flat button drawn in the shared pink bevel style of Pigmee GUIs. */
public final class PigmeeButton extends Button {
    private boolean highlighted;
    private Component secondary;

    public PigmeeButton(int x, int y, int width, int height, Component label, OnPress onPress) {
        super(x, y, width, height, label, onPress, DEFAULT_NARRATION);
    }

    public void setHighlighted(boolean highlighted) {
        this.highlighted = highlighted;
    }

    public void setSecondary(Component secondary) {
        this.secondary = secondary;
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x0 = getX(), y0 = getY(), x1 = x0 + width, y1 = y0 + height;
        boolean hot = active && isHoveredOrFocused();
        graphics.fill(x0, y0, x1, y1, PigmeeUi.BORDER);
        if (highlighted && active) {
            graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, PigmeeUi.LIGHT);
            graphics.fill(x0 + 2, y0 + 2, x1 - 1, y1 - 1, PigmeeUi.BORDER);
            graphics.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, hot ? PigmeeUi.HEADER_HOVER : PigmeeUi.HEADER);
        } else {
            graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, active ? PigmeeUi.LIGHT : PigmeeUi.PANEL);
            graphics.fill(x0 + 2, y0 + 2, x1 - 1, y1 - 1, active ? PigmeeUi.SHADOW : PigmeeUi.PANEL);
            graphics.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, !active ? PigmeeUi.PANEL : hot ? PigmeeUi.BUTTON_HOVER : PigmeeUi.SLOT);
        }
        var font = Minecraft.getInstance().font;
        int color = highlighted && active ? 0xffffffff : active ? (hot ? PigmeeUi.TEXT_HOVER : PigmeeUi.TEXT) : PigmeeUi.SHADOW;
        int textY = y0 + (height - 8) / 2;
        String label = getMessage().getString();
        if (secondary != null) {
            String right = secondary.getString();
            int rightW = font.width(right);
            int maxLeft = Math.max(8, width - 14 - rightW);
            if (font.width(label) > maxLeft) {
                label = font.plainSubstrByWidth(label, Math.max(4, maxLeft - font.width("…"))) + "…";
            }
            graphics.text(font, label, x0 + 6, textY, color, false);
            graphics.text(font, right, x1 - 6 - rightW, textY, color, false);
            return;
        }
        int maxText = Math.max(8, width - 6);
        if (font.width(label) > maxText) {
            label = font.plainSubstrByWidth(label, Math.max(4, maxText - font.width("…"))) + "…";
        }
        graphics.text(font, label, x0 + (width - font.width(label)) / 2, textY, color, false);
    }
}
