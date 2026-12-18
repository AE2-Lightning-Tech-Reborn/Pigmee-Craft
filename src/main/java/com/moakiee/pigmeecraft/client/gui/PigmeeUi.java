package com.moakiee.pigmeecraft.client.gui;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

/** Shared pink bevel palette and drawing helpers for Pigmee custom GUIs. */
public final class PigmeeUi {
    public static final int BORDER = 0xff504143;
    public static final int LIGHT = 0xffede5e5;
    public static final int SHADOW = 0xffa08a94;
    public static final int PANEL = 0xffdcc6cd;
    public static final int SLOT = 0xffbda4ac;
    public static final int SLOT_TOP = 0xffa98f99;
    public static final int HEADER = 0xffb85f83;
    public static final int HEADER_HOVER = 0xffc96d91;
    public static final int BUTTON_HOVER = 0xffcdb5bd;
    public static final int WELL = 0xff725466;
    public static final int TEXT = 0xff49333f;
    public static final int TEXT_HOVER = 0xff2c1f27;
    public static final int MUTED = 0xff694156;
    public static final int ACCENT_TEXT = 0xff923558;

    private PigmeeUi() {}

    public static void drawWindow(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        graphics.fill(x, y, x + width, y + height, BORDER);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, LIGHT);
        graphics.fill(x + 1, y + height - 3, x + width - 1, y + height - 1, SHADOW);
        graphics.fill(x + 2, y + 2, x + width - 2, y + height - 4, PANEL);
        graphics.fill(x + 2, y + 2, x + width - 2, y + 19, HEADER);
    }

    public static void drawSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, LIGHT);
        graphics.fill(x, y - 1, x + 16, y + 16, SLOT_TOP);
        graphics.fill(x, y, x + 16, y + 16, SLOT);
    }

    public static void drawWell(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int fill) {
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, LIGHT);
        graphics.fill(x - 1, y - 1, x + width, y + height, SLOT_TOP);
        graphics.fill(x, y, x + width, y + height, fill);
    }

    public static void drawDivider(GuiGraphicsExtractor graphics, int x, int y, int height) {
        graphics.fill(x, y, x + 1, y + height, SHADOW);
        graphics.fill(x + 1, y, x + 2, y + height, LIGHT);
    }

    public static EditBox styledEditBox(Font font, int x, int y, int width, int maxLength, Component label) {
        EditBox box = new EditBox(font, x + 4, y + 5, width - 8, 12, label);
        box.setMaxLength(maxLength);
        box.setBordered(false);
        box.setTextColor(0xffffffff);
        box.setTextColorUneditable(PANEL);
        return box;
    }
}
