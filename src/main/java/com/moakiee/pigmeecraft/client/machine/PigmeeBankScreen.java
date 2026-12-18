package com.moakiee.pigmeecraft.client.machine;

import com.moakiee.pigmeecraft.client.gui.PigmeeButton;
import com.moakiee.pigmeecraft.client.gui.PigmeeUi;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import java.math.BigInteger;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public final class PigmeeBankScreen extends AbstractContainerScreen<PigmeeBankMenu> {
    // Reuses the assembler texture so the player inventory matches the other Pigmee GUIs.
    private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath(
            com.moakiee.pigmeecraft.PigmeeCraft.MODID, "textures/gui/pigmee_molecular_assembler.png");
    private Button discard;
    public PigmeeBankScreen(PigmeeBankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 248, 237);
        inventoryLabelX = 44;
        inventoryLabelY = 140;
    }
    @Override protected void init() {
        super.init();
        if (menu.isFluid()) {
            addRenderableWidget(button(text("fluid_deposit"), 0, 12, 70, text("fluid_transfer_tip")));
            addRenderableWidget(button(text("fluid_withdraw"), 1, 88, 70, text("fluid_transfer_tip")));
        }
        discard = addRenderableWidget(button(text("discard"), 2, 164, 72, text("discard_tip")));
    }
    private Button button(Component label, int id, int x, int width, Component tip) {
        Button button = new PigmeeButton(leftPos + x, topPos + 117, width, 20, label, b -> send(id));
        button.setTooltip(Tooltip.create(tip));
        return button;
    }
    private static Component text(String name, Object... args) {
        return Component.translatable("gui.pigmeecraft.pigmee_bank." + name, args);
    }
    private void send(int button) {
        if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button);
    }
    @Override protected void containerTick() { super.containerTick(); discard.active = menu.canDiscardDust(); }
    @Override public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        PigmeeUi.drawWindow(graphics, x, y, imageWidth, imageHeight);
        // Player inventory + hotbar block, copied 1:1 from the assembler texture.
        graphics.blit(RenderPipelines.GUI_TEXTURED, TEXTURE, x + 43, y + 151, 7, 114, 162, 76, 256, 256);
        for (int i = 0; i < 2 && i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            if (!slot.isActive()) continue;
            PigmeeUi.drawSlot(graphics, x + slot.x, y + slot.y);
        }
        if (menu.isFluid()) {
            graphics.fill(x + 12, y + 35, x + 236, y + 52, PigmeeUi.WELL);
            var fluid = menu.snapshot().fluid();
            if (!fluid.isEmpty()) {
                BigInteger capacity = com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger.UNIT.multiply(BigInteger.valueOf(8_192_000));
                int filled = new BigInteger(menu.snapshot().principalUnits()).multiply(BigInteger.valueOf(222))
                        .divide(capacity).min(BigInteger.valueOf(222)).intValue();
                int color = com.moakiee.pigmeecraft.client.render.PigmeeTankBlockEntityRenderer.fluidColor(fluid) | 0xff000000;
                graphics.fill(x + 13, y + 36, x + 13 + filled, y + 51, color);
            }
        }
        graphics.fill(x + 12, y + 106, x + 236, y + 112, PigmeeUi.SLOT);
        int progress = Math.clamp((menu.returnRate() - 500_000) * 224 / 450_000, 0, 224);
        graphics.fill(x + 12, y + 106, x + 12 + progress, y + 112, PigmeeUi.HEADER);
    }
    private void line(GuiGraphicsExtractor graphics, Component text, int y, int color) {
        String value = text.getString();
        if (font.width(value) > 224) value = font.plainSubstrByWidth(value, 214) + "…";
        graphics.text(font, value, 12, y, color, false);
    }
    @Override protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.nextStratum();
        graphics.text(font, title, 8, 6, 0xffffffff, false);
        if (menu.isFluid()) {
            line(graphics, text("fluid_capacity"), 23, PigmeeUi.TEXT);
            var fluid = menu.snapshot().fluid();
            Component fluidName = fluid.isEmpty() ? text("empty_fluid") : fluid.getHoverName();
            graphics.text(font, fluidName, 124 - font.width(fluidName) / 2, 39, 0xffffffff, false);
        } else {
            graphics.text(font, text("output"), 12, 23, PigmeeUi.TEXT, false);
            graphics.text(font, text("type"), 195, 23, PigmeeUi.TEXT, false);
            boolean upgraded = PigmeeCompat.hasExactCpu()
                    && menu.getSlot(0).getItem().is(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.asItem())
                    && menu.snapshot().item().is(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.asItem());
            graphics.centeredText(font, text(upgraded ? "big_ready" : "fee"), imageWidth / 2, 34, PigmeeUi.MUTED);
            graphics.centeredText(font, text(upgraded ? "big_remainder" : "cap"), imageWidth / 2, 47, PigmeeUi.MUTED);
            graphics.text(font, text("shift_in"), 12, 119, PigmeeUi.TEXT, false);
            graphics.text(font, text("shift_out"), 12, 130, PigmeeUi.TEXT, false);
        }
        line(graphics, text("principal", menu.principalText()), 58, PigmeeUi.TEXT);
        line(graphics, text("estimate", menu.expectedText()), 70, PigmeeUi.TEXT);
        line(graphics, text("available", menu.availableText()), 82, PigmeeUi.TEXT);
        line(graphics, text("rate", menu.returnRate() == 0 ? "—" : String.format(Locale.ROOT, "%.4f%%", menu.returnRate() / 10000.0)),
                94, PigmeeUi.ACCENT_TEXT);
        graphics.text(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PigmeeUi.TEXT, false);
        graphics.nextStratum();
    }
    @Override public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        extractTooltip(graphics, mouseX, mouseY);
        if (isHovering(12, 58, 224, 54, mouseX, mouseY)) {
            Component detail = Component.empty().append(text("principal", menu.principalText())).append("\n")
                    .append(text("estimate", menu.expectedText())).append("\n")
                    .append(text("available", menu.availableText())).append("\n").append(text("growth_tip"));
            graphics.setTooltipForNextFrame(font, font.split(detail, 280), mouseX, mouseY);
        }
    }
}
