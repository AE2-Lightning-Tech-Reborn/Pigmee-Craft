package com.moakiee.pigmeecraft.client.machine;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.client.gui.PigmeeButton;
import com.moakiee.pigmeecraft.client.gui.PigmeeUi;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import java.math.BigInteger;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

public final class PigmeeBankScreen extends AbstractContainerScreen<PigmeeBankMenu> {
    // Reuses the assembler texture so the player inventory matches the other Pigmee GUIs.
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            com.moakiee.pigmeecraft.PigmeeCraft.MODID, "textures/gui/pigmee_molecular_assembler.png");
    private static final int PAPER = 0xfff1dfe5;
    private Button discard;
    public PigmeeBankScreen(PigmeeBankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 248;
        imageHeight = 237;
        inventoryLabelX = 44;
        inventoryLabelY = 141;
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
        Button button = new PigmeeButton(leftPos + x, topPos + 117, width, 18, label, b -> send(id));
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
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        PigmeeUi.drawWindow(graphics, x, y, imageWidth, imageHeight);
        // Player inventory + hotbar block, copied 1:1 from the assembler texture.
        graphics.blit(TEXTURE, x + 43, y + 151, 7, 114, 162, 76, 256, 256);
        for (int i = 0; i < 2 && i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            if (!slot.isActive()) continue;
            PigmeeUi.drawSlot(graphics, x + slot.x, y + slot.y);
        }
        if (menu.isFluid()) {
            PigmeeUi.drawWell(graphics, x + 12, y + 36, 224, 16, PigmeeUi.WELL);
            var fluid = menu.snapshot().fluid();
            if (!fluid.isEmpty()) {
                BigInteger capacity = com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger.UNIT.multiply(BigInteger.valueOf(8_192_000));
                int filled = new BigInteger(menu.snapshot().principalUnits()).multiply(BigInteger.valueOf(222))
                        .divide(capacity).min(BigInteger.valueOf(222)).intValue();
                int color = IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid) | 0xff000000;
                graphics.fill(x + 13, y + 37, x + 13 + filled, y + 51, color);
            }
        }
        graphics.fill(x + 12, y + 57, x + 236, y + 113, PigmeeUi.SLOT_TOP);
        graphics.fill(x + 13, y + 58, x + 235, y + 112, PAPER);
        graphics.fill(x + 18, y + 104, x + 230, y + 110, PigmeeUi.SHADOW);
        graphics.fill(x + 19, y + 105, x + 229, y + 109, PigmeeUi.SLOT);
        int progress = net.minecraft.util.Mth.clamp((menu.returnRate() - 500_000) * 210 / 450_000, 0, 210);
        if (progress > 0) graphics.fill(x + 19, y + 105, x + 19 + progress, y + 109, PigmeeUi.HEADER);
    }
    private void line(GuiGraphics graphics, Component text, int y, int color) {
        String value = text.getString();
        if (font.width(value) > 224) value = font.plainSubstrByWidth(value, 214) + "…";
        graphics.drawString(font, value, 12, y, color, false);
    }
    private void centered(GuiGraphics graphics, Component text, int y, int color) {
        String value = text.getString();
        int max = 160;
        if (font.width(value) > max) value = font.plainSubstrByWidth(value, max - font.width("…")) + "…";
        graphics.drawString(font, value, (imageWidth - font.width(value)) / 2, y, color, false);
    }
    private void ledgerRow(GuiGraphics graphics, String key, String value, int y, int valueColor) {
        String label = text(key, "").getString().replaceAll("[:：]\\s*$", "");
        int valW = font.width(value);
        int maxVal = 136;
        if (valW > maxVal) {
            value = font.plainSubstrByWidth(value, maxVal - font.width("…")) + "…";
            valW = font.width(value);
        }
        int maxLabel = Math.max(16, 206 - valW);
        if (font.width(label) > maxLabel) label = font.plainSubstrByWidth(label, maxLabel - font.width("…")) + "…";
        graphics.drawString(font, label, 18, y, PigmeeUi.MUTED, false);
        graphics.drawString(font, value, 230 - valW, y, valueColor, false);
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.flush();
        graphics.drawString(font, title, 10, 6, 0xffffffff, false);
        if (menu.isFluid()) {
            line(graphics, text("fluid_capacity"), 23, PigmeeUi.TEXT);
            var fluid = menu.snapshot().fluid();
            Component fluidName = fluid.isEmpty() ? text("empty_fluid") : fluid.getDisplayName();
            graphics.drawString(font, fluidName, 124 - font.width(fluidName) / 2, 40, 0xffffffff, true);
        } else {
            graphics.drawString(font, text("output"), 12, 23, PigmeeUi.TEXT, false);
            var type = text("type");
            graphics.drawString(font, type, 236 - font.width(type), 23, PigmeeUi.TEXT, false);
            boolean upgraded = PigmeeCompat.hasExactCpu()
                    && menu.getSlot(0).getItem().is(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get().asItem())
                    && menu.snapshot().item().is(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get().asItem());
            centered(graphics, text(upgraded ? "big_ready" : "fee"), 33, PigmeeUi.MUTED);
            centered(graphics, text(upgraded ? "big_remainder" : "cap"), 45, PigmeeUi.MUTED);
            graphics.drawString(font, text("shift_in"), 12, 116, PigmeeUi.TEXT, false);
            graphics.drawString(font, text("shift_out"), 12, 127, PigmeeUi.TEXT, false);
        }
        ledgerRow(graphics, "principal", menu.principalText(), 60, PigmeeUi.TEXT);
        ledgerRow(graphics, "estimate", menu.expectedText(), 71, PigmeeUi.TEXT);
        ledgerRow(graphics, "available", menu.availableText(), 82, PigmeeUi.TEXT);
        ledgerRow(graphics, "rate", menu.returnRate() == 0 ? "—" : String.format(Locale.ROOT, "%.4f%%", menu.returnRate() / 10000.0),
                93, PigmeeUi.ACCENT_TEXT);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, PigmeeUi.TEXT, false);
        graphics.flush();
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(12, 57, 224, 56, mouseX, mouseY)) {
            Component detail = Component.empty().append(text("principal", menu.principalText())).append("\n")
                    .append(text("estimate", menu.expectedText())).append("\n")
                    .append(text("available", menu.availableText())).append("\n").append(text("growth_tip"));
            graphics.renderTooltip(font, font.split(detail, 280), mouseX, mouseY);
        }
    }
}
