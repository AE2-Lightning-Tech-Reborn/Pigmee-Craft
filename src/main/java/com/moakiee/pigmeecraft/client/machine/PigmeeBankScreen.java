package com.moakiee.pigmeecraft.client.machine;

import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import java.math.BigInteger;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.util.Mth;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraftforge.client.extensions.common.IClientFluidTypeExtensions;

public final class PigmeeBankScreen extends AbstractContainerScreen<PigmeeBankMenu> {
    private Button discard;
    public PigmeeBankScreen(PigmeeBankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 248;
        imageHeight = 230;
        inventoryLabelX = 44;
        inventoryLabelY = 140;
    }
    @Override protected void init() {
        super.init();
        if (menu.isFluid()) {
            addRenderableWidget(Button.builder(text("fluid_deposit"), b -> send(0))
                    .bounds(leftPos + 12, topPos + 117, 70, 20)
                    .tooltip(Tooltip.create(text("fluid_transfer_tip"))).build());
            addRenderableWidget(Button.builder(text("fluid_withdraw"), b -> send(1))
                    .bounds(leftPos + 88, topPos + 117, 70, 20)
                    .tooltip(Tooltip.create(text("fluid_transfer_tip"))).build());
        }
        discard = addRenderableWidget(Button.builder(text("discard"), b -> send(2))
                .bounds(leftPos + 164, topPos + 117, 72, 20)
                .tooltip(Tooltip.create(text("discard_tip"))).build());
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
        graphics.fill(x, y, x + imageWidth, y + imageHeight, 0xff352832);
        graphics.fill(x + 2, y + 2, x + imageWidth - 2, y + imageHeight - 2, 0xfff2dce5);
        graphics.fill(x + 2, y + 2, x + imageWidth - 2, y + 19, 0xffb85f83);
        for (var slot : menu.slots) if (slot.isActive()) {
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, 0xff725466);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, 0xffd3b8c5);
        }
        if (menu.isFluid()) {
            graphics.fill(x + 12, y + 35, x + 236, y + 52, 0xff725466);
            var fluid = menu.snapshot().fluid();
            if (!fluid.isEmpty()) {
                BigInteger capacity = com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger.UNIT.multiply(BigInteger.valueOf(8_192_000));
                int filled = new BigInteger(menu.snapshot().principalUnits()).multiply(BigInteger.valueOf(222))
                        .divide(capacity).min(BigInteger.valueOf(222)).intValue();
                int color = IClientFluidTypeExtensions.of(fluid.getFluid()).getTintColor(fluid) | 0xff000000;
                graphics.fill(x + 13, y + 36, x + 13 + filled, y + 51, color);
            }
        }
        graphics.fill(x + 12, y + 106, x + 236, y + 112, 0xffd3b8c5);
        int progress = Mth.clamp((menu.returnRate() - 500_000) * 224 / 450_000, 0, 224);
        graphics.fill(x + 12, y + 106, x + 12 + progress, y + 112, 0xffb85f83);
    }
    private void line(GuiGraphics graphics, Component text, int y, int color) {
        String value = text.getString();
        if (font.width(value) > 224) value = font.plainSubstrByWidth(value, 214) + "…";
        graphics.drawString(font, value, 12, y, color, false);
    }
    @Override protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        graphics.flush();
        graphics.drawString(font, title, 8, 6, 0xffffffff, false);
        if (menu.isFluid()) {
            line(graphics, text("fluid_capacity"), 23, 0xff49333f);
            var fluid = menu.snapshot().fluid();
            Component fluidName = fluid.isEmpty() ? text("empty_fluid") : fluid.getDisplayName();
            graphics.drawString(font, fluidName, 124 - font.width(fluidName) / 2, 39, 0xffffffff, false);
        } else {
            graphics.drawString(font, text("output"), 12, 23, 0xff49333f, false);
            graphics.drawString(font, text("type"), 195, 23, 0xff49333f, false);
            graphics.drawCenteredString(font, text("fee"), imageWidth / 2, 34, 0xff694156);
            graphics.drawCenteredString(font, text("cap"), imageWidth / 2, 47, 0xff694156);
            graphics.drawString(font, text("shift_in"), 12, 119, 0xff49333f, false);
            graphics.drawString(font, text("shift_out"), 12, 130, 0xff49333f, false);
        }
        line(graphics, text("principal", menu.principalText()), 58, 0xff49333f);
        line(graphics, text("estimate", menu.expectedText()), 70, 0xff49333f);
        line(graphics, text("available", menu.availableText()), 82, 0xff49333f);
        line(graphics, text("rate", menu.returnRate() == 0 ? "—" : String.format(Locale.ROOT, "%.4f%%", menu.returnRate() / 10000.0)),
                94, 0xff923558);
        graphics.drawString(font, playerInventoryTitle, inventoryLabelX, inventoryLabelY, 0xff49333f, false);
        graphics.flush();
    }
    @Override public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        if (isHovering(12, 58, 224, 54, mouseX, mouseY)) {
            Component detail = Component.empty().append(text("principal", menu.principalText())).append("\n")
                    .append(text("estimate", menu.expectedText())).append("\n")
                    .append(text("available", menu.availableText())).append("\n").append(text("growth_tip"));
            graphics.renderTooltip(font, font.split(detail, 280), mouseX, mouseY);
        }
    }
}
