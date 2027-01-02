package com.moakiee.pigmeecraft.client.machine;

import appeng.client.gui.style.BackgroundGenerator;
import appeng.client.gui.style.Blitter;
import com.moakiee.ae2lt.item.ClosedLoopPatternItem;
import com.moakiee.pigmeecraft.menu.BigMentalmathMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public final class BigMentalmathScreen extends AbstractContainerScreen<BigMentalmathMenu> {
    private Button previous;
    private Button next;

    public BigMentalmathScreen(BigMentalmathMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, 201);
        titleLabelY = 8;
        inventoryLabelY = 105;
    }

    @Override protected void init() {
        super.init();
        previous = pageButton(0, 99, "<");
        next = pageButton(1, 152, ">");
    }

    private Button pageButton(int id, int x, String label) {
        return addRenderableWidget(Button.builder(Component.literal(label), b ->
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id))
                .bounds(leftPos + x, topPos + 4, 16, 16).build());
    }

    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tick) {
        super.extractBackground(graphics, mouseX, mouseY, tick);
        BackgroundGenerator.draw(imageWidth, imageHeight, graphics, leftPos, topPos);
        var texture = Blitter.texture("guis/terminal.png");
        for (int row = 0; row < 4; row++) {
            texture.src(7, row == 0 ? 17 : row == 3 ? 53 : 35, 162, 18)
                    .dest(leftPos + 7, topPos + 23 + 18 * row).blit(graphics);
        }
        texture.src(7, 85, 162, 76).dest(leftPos + 7, topPos + 118).blit(graphics);
    }

    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int x, int y) {
        String titleText = title.getString();
        if (font.width(titleText) > 88) titleText = font.plainSubstrByWidth(titleText, 88 - font.width("…")) + "…";
        graphics.text(font, titleText, titleLabelX, titleLabelY, 0x404040, false);
        String page = (menu.page() + 1) + "/" + menu.pages();
        graphics.text(font, page, 134 - font.width(page) / 2, 8, 0xff404040, false);
        graphics.text(font, Component.translatable("gui.pigmeecraft.bi.retrieve"), 8, 105, 0xff404040, false);
    }

    @Override protected void extractSlot(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY) {
        var stack = slot.getItem();
        if (slot.index < BigMentalmathMenu.PAGE_SIZE && stack.getItem() instanceof ClosedLoopPatternItem pattern) {
            var output = pattern.getOutput(stack);
            if (!output.isEmpty()) {
                graphics.item(output, slot.x, slot.y);
                return;
            }
        }
        super.extractSlot(graphics, slot, mouseX, mouseY);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tick) {
        previous.active = menu.page() > 0;
        next.active = menu.page() + 1 < menu.pages();
        super.extractRenderState(graphics, mouseX, mouseY, tick);
        extractTooltip(graphics, mouseX, mouseY);
    }
}
