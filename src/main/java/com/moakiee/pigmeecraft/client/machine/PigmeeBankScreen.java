package com.moakiee.pigmeecraft.client.machine;

import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import java.math.BigInteger;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;

public final class PigmeeBankScreen extends AbstractContainerScreen<PigmeeBankMenu> {
    // Reuses the assembler texture so the player inventory matches the other Pigmee GUIs.
    private static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(
            com.moakiee.pigmeecraft.PigmeeCraft.MODID, "textures/gui/pigmee_molecular_assembler.png");
    private static final int BORDER = 0xff504143, LIGHT = 0xffede5e5, SHADOW = 0xffa08a94,
            PANEL = 0xffdcc6cd, SLOT = 0xffbda4ac, SLOT_TOP = 0xffa98f99;
    private Button discard;
    public PigmeeBankScreen(PigmeeBankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 248;
        imageHeight = 237;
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
    @Override protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        int x = leftPos, y = topPos;
        int w = imageWidth, h = imageHeight;
        graphics.fill(x, y, x + w, y + h, BORDER);
        graphics.fill(x + 1, y + 1, x + w - 1, y + h - 1, LIGHT);
        graphics.fill(x + 1, y + h - 3, x + w - 1, y + h - 1, SHADOW);
        graphics.fill(x + 2, y + 2, x + w - 2, y + h - 4, PANEL);
        graphics.fill(x + 2, y + 2, x + w - 2, y + 19, 0xffb85f83);
        // Player inventory + hotbar block, copied 1:1 from the assembler texture.
        graphics.blit(TEXTURE, x + 43, y + 151, 7, 114, 162, 76, 256, 256);
        for (int i = 0; i < 2 && i < menu.slots.size(); i++) {
            var slot = menu.slots.get(i);
            if (!slot.isActive()) continue;
            graphics.fill(x + slot.x - 1, y + slot.y - 1, x + slot.x + 17, y + slot.y + 17, LIGHT);
            graphics.fill(x + slot.x, y + slot.y - 1, x + slot.x + 16, y + slot.y + 16, SLOT_TOP);
            graphics.fill(x + slot.x, y + slot.y, x + slot.x + 16, y + slot.y + 16, SLOT);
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
        graphics.fill(x + 12, y + 106, x + 236, y + 112, SLOT);
        int progress = Math.clamp((menu.returnRate() - 500_000) * 224 / 450_000, 0, 224);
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
            Component fluidName = fluid.isEmpty() ? text("empty_fluid") : fluid.getHoverName();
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

    /** Flat button drawn in the same pink bevel style as the Pigmee texture GUIs. */
    private static final class PigmeeButton extends Button {
        PigmeeButton(int x, int y, int width, int height, Component label, OnPress onPress) {
            super(x, y, width, height, label, onPress, DEFAULT_NARRATION);
        }
        @Override protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int x0 = getX(), y0 = getY(), x1 = x0 + width, y1 = y0 + height;
            boolean hot = active && isHoveredOrFocused();
            graphics.fill(x0, y0, x1, y1, BORDER);
            graphics.fill(x0 + 1, y0 + 1, x1 - 1, y1 - 1, active ? LIGHT : PANEL);
            graphics.fill(x0 + 2, y0 + 2, x1 - 1, y1 - 1, active ? SHADOW : PANEL);
            graphics.fill(x0 + 2, y0 + 2, x1 - 2, y1 - 2, !active ? PANEL : hot ? 0xffcdb5bd : SLOT);
            var font = net.minecraft.client.Minecraft.getInstance().font;
            int color = active ? (hot ? 0xff2c1f27 : 0xff49333f) : SHADOW;
            graphics.drawString(font, getMessage(), x0 + (width - font.width(getMessage())) / 2,
                    y0 + (height - 8) / 2, color, false);
        }
    }
}
