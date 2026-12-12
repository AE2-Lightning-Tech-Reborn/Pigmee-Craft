package com.moakiee.pigmeecraft.client.workstation;

import com.moakiee.pigmeecraft.client.PigmeeClientKeybinds;
import com.moakiee.pigmeecraft.client.gui.PigmeeButton;
import com.moakiee.pigmeecraft.client.gui.PigmeeUi;
import com.moakiee.pigmeecraft.workstation.PigmeeOverviewActionPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeOverviewPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeRemoteControlItem;
import com.moakiee.pigmeecraft.workstation.PigmeeVariant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;

/** Pigmee Workstation overview panel styled after the shared pink-bevel Pigmee Bank / Tank GUI. */
public final class PigmeeOverviewScreen extends Screen {
    private static final int WINDOW_WIDTH = 318;
    private static final int WINDOW_HEIGHT = 238;
    private static final int PAGE_SIZE = 6;

    private PigmeeOverviewPacket data;
    private int leftPos;
    private int topPos;
    private int page;
    private UUID selectedId;
    private Component localNotice = Component.empty();

    private final List<PigmeeButton> rowButtons = new ArrayList<>();
    private PigmeeButton prevButton;
    private PigmeeButton nextButton;
    private PigmeeButton refreshButton;
    private PigmeeButton controlButton;
    private PigmeeButton parkButton;
    private PigmeeButton bindButton;
    private PigmeeButton stopAiButton;
    private PigmeeButton copyButton;
    private PigmeeButton recoverButton;

    public PigmeeOverviewScreen(PigmeeOverviewPacket data) {
        super(text("title"));
        this.data = data;
        this.localNotice = data.notice() == null ? Component.empty() : data.notice();
        selectInitial();
    }

    public static void receive(PigmeeOverviewPacket packet) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PigmeeOverviewScreen current) {
            current.applyUpdate(packet);
        } else if (packet.openScreen()) {
            mc.setScreen(new PigmeeOverviewScreen(packet));
        }
    }

    private void applyUpdate(PigmeeOverviewPacket packet) {
        this.data = packet;
        localNotice = packet.notice() == null ? Component.empty() : packet.notice();
        if (findSelected() == null) selectInitial();
        refreshWidgets();
    }

    private void selectInitial() {
        selectedId = data.heldBoundActor();
        if (findSelected() == null) {
            selectedId = data.entries().isEmpty() ? null : data.entries().getFirst().actorId();
        }
    }

    private void changePage(int delta) {
        int start = (page + delta) * PAGE_SIZE;
        if (start >= 0 && start < data.entries().size()) selectIndex(start);
    }

    private void selectIndex(int index) {
        selectedId = data.entries().get(index).actorId();
        localNotice = Component.empty();
        refreshWidgets();
    }

    private PigmeeOverviewPacket.Entry findSelected() {
        if (selectedId == null) return null;
        for (var entry : data.entries()) {
            if (entry.actorId().equals(selectedId)) return entry;
        }
        return null;
    }

    private static Component text(String key, Object... args) {
        return Component.translatable("gui.pigmeecraft.workstation_overview." + key, args);
    }

    @Override
    protected void init() {
        leftPos = (width - WINDOW_WIDTH) / 2;
        topPos = (height - WINDOW_HEIGHT) / 2;
        rowButtons.clear();
        for (int i = 0; i < PAGE_SIZE; i++) {
            final int slot = i;
            rowButtons.add(addRenderableWidget(new PigmeeButton(
                    leftPos + 8, topPos + 37 + i * 22, 104, 20, Component.empty(), b -> selectSlot(slot))));
        }
        prevButton = addRenderableWidget(new PigmeeButton(
                leftPos + 8, topPos + 172, 34, 18, Component.literal("<"), b -> changePage(-1)));
        nextButton = addRenderableWidget(new PigmeeButton(
                leftPos + 78, topPos + 172, 34, 18, Component.literal(">"), b -> changePage(1)));
        refreshButton = addRenderableWidget(new PigmeeButton(
                leftPos + 8, topPos + 195, 104, 18, text("refresh"),
                b -> sendAction(PigmeeOverviewActionPacket.REFRESH, null)));

        int rx = leftPos + 126;
        controlButton = addRenderableWidget(new PigmeeButton(
                rx, topPos + 146, 89, 18, text("control"), b -> {
                    var entry = findSelected();
                    if (entry != null) sendAction(PigmeeOverviewActionPacket.CONTROL, entry.actorId());
                }));
        parkButton = addRenderableWidget(new PigmeeButton(
                rx + 95, topPos + 146, 89, 18, text("park"), b -> {
                    var entry = findSelected();
                    if (entry != null) sendAction("ACTIVE".equals(entry.state())
                            ? PigmeeOverviewActionPacket.PARK : PigmeeOverviewActionPacket.WAKE, entry.actorId());
                }));
        bindButton = addRenderableWidget(new PigmeeButton(
                rx, topPos + 168, 89, 18, text("bind"), b -> {
                    var entry = findSelected();
                    if (entry == null) return;
                    boolean alreadyBound = entry.actorId().equals(data.heldBoundActor());
                    sendAction(alreadyBound ? PigmeeOverviewActionPacket.UNBIND : PigmeeOverviewActionPacket.BIND,
                            alreadyBound ? null : entry.actorId());
                }));
        stopAiButton = addRenderableWidget(new PigmeeButton(
                rx + 95, topPos + 168, 89, 18, text("stop_ai"), b -> {
                    var entry = findSelected();
                    if (entry != null) sendAction(PigmeeOverviewActionPacket.STOP_AI, entry.actorId());
                }));
        copyButton = addRenderableWidget(new PigmeeButton(
                rx, topPos + 190, 89, 18, text("copy_coords"), b -> {
                    var entry = findSelected();
                    if (entry != null && minecraft != null) {
                        String coords = entry.x() + " " + entry.y() + " " + entry.z();
                        minecraft.keyboardHandler.setClipboard(coords);
                        localNotice = text("copied", coords);
                    }
                }));
        recoverButton = addRenderableWidget(new PigmeeButton(
                rx + 95, topPos + 190, 89, 18, text("recover"), b -> {
                    var entry = findSelected();
                    if (entry != null) sendAction(PigmeeOverviewActionPacket.RECOVER, entry.actorId());
                }));
        refreshWidgets();
    }

    private void selectSlot(int slot) {
        int index = page * PAGE_SIZE + slot;
        if (index >= 0 && index < data.entries().size()) {
            selectIndex(index);
        }
    }

    private void sendAction(int action, UUID actorId) {
        PacketDistributor.sendToServer(new PigmeeOverviewActionPacket(action, actorId));
    }

    private void refreshWidgets() {
        // Parking or waking a Pigmee can change its position in the sorted list.
        var selected = findSelected();
        page = selected == null ? 0 : data.entries().indexOf(selected) / PAGE_SIZE;
        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = page * PAGE_SIZE + i;
            PigmeeButton btn = rowButtons.get(i);
            if (index < data.entries().size()) {
                var entry = data.entries().get(index);
                btn.visible = true;
                btn.active = true;
                btn.setHighlighted(entry.actorId().equals(selectedId));
                btn.setMessage(Component.literal(stateTag(entry) + " " + entry.name()));
            } else {
                btn.visible = false;
                btn.active = false;
                btn.setHighlighted(false);
            }
        }
        prevButton.active = page > 0;
        nextButton.active = (page + 1) * PAGE_SIZE < data.entries().size();

        boolean hasSelected = selected != null;
        controlButton.visible = hasSelected;
        parkButton.visible = hasSelected;
        bindButton.visible = hasSelected;
        stopAiButton.visible = hasSelected;
        copyButton.visible = hasSelected;
        recoverButton.visible = hasSelected;
        if (!hasSelected) return;

        boolean isActive = "ACTIVE".equals(selected.state());
        boolean isDormant = "DORMANT".equals(selected.state());
        boolean isDead = "DEAD".equals(selected.state());
        boolean isAi = selected.controlMode() == PigmeeOverviewPacket.CONTROL_AI;
        boolean boundHere = selected.actorId().equals(data.heldBoundActor());

        controlButton.active = (isActive || isDormant) && data.holdingRemote();
        controlButton.setHighlighted(controlButton.active);
        controlButton.setTooltip(Tooltip.create(data.holdingRemote()
                ? text("control_tip")
                : text("need_remote")));

        parkButton.setMessage(isActive ? text("park") : text("wake"));
        parkButton.active = isActive || isDormant;
        parkButton.setHighlighted(false);
        parkButton.setTooltip(Tooltip.create(isActive ? text("park_tip") : text("wake_tip")));

        bindButton.setMessage(boundHere ? text("unbind") : text("bind"));
        bindButton.active = data.holdingRemote();
        bindButton.setHighlighted(false);
        bindButton.setTooltip(Tooltip.create(data.holdingRemote()
                ? (boundHere ? text("unbind_tip") : text("bind_tip"))
                : text("need_remote")));

        stopAiButton.active = isAi;
        stopAiButton.setHighlighted(isAi);
        stopAiButton.setTooltip(Tooltip.create(isAi ? text("stop_ai_tip") : text("ai_idle")));

        copyButton.active = true;
        copyButton.setTooltip(Tooltip.create(text("copy_coords_tip")));

        boolean hasItems = isDead && selected.recoverable();
        boolean offhandBound = minecraft.player != null
                && minecraft.player.getOffhandItem().getItem() instanceof PigmeeRemoteControlItem
                && selected.actorId().equals(PigmeeRemoteControlItem.bound(minecraft.player.getOffhandItem()));
        recoverButton.active = hasItems && (boundHere || offhandBound);
        recoverButton.setHighlighted(recoverButton.active);
        recoverButton.setTooltip(Tooltip.create(!hasItems ? text("recover_unavailable")
                : recoverButton.active ? text("recover_tip")
                : data.holdingRemote() ? Component.translatable("message.pigmeecraft.workstation.recover_bind") : text("need_remote")));
    }

    private static String stateTag(PigmeeOverviewPacket.Entry entry) {
        if (entry.controlMode() == PigmeeOverviewPacket.CONTROL_AI) return "[AI]";
        return switch (entry.state()) {
            case "ACTIVE" -> "[●]";
            case "DORMANT" -> "[○]";
            case "CARRIED" -> "[◆]";
            case "DEAD" -> "[×]";
            case "QUARANTINED" -> "[!]";
            default -> "[?]";
        };
    }

    private static ItemStack variantIcon(int variantIndex) {
        var variants = PigmeeVariant.values();
        PigmeeVariant variant = variantIndex >= 0 && variantIndex < variants.length
                ? variants[variantIndex]
                : PigmeeVariant.NORMAL;
        return new ItemStack(BuiltInRegistries.BLOCK.get(variant.blockId()).asItem());
    }

    private static Component variantLabel(int variantIndex) {
        var variants = PigmeeVariant.values();
        PigmeeVariant variant = variantIndex >= 0 && variantIndex < variants.length
                ? variants[variantIndex]
                : PigmeeVariant.NORMAL;
        return switch (variant) {
            case NORMAL -> text("variant.normal");
            case HYPERDIMENSIONAL -> text("variant.hyperdimensional");
            case CREATIVE -> text("variant.creative");
        };
    }

    private static Component stateLabel(String state) {
        return text("state." + state.toLowerCase(Locale.ROOT));
    }

    private static Component dimensionLabel(String dim) {
        return switch (dim) {
            case "minecraft:overworld" -> text("dim.overworld");
            case "minecraft:the_nether" -> text("dim.nether");
            case "minecraft:the_end" -> text("dim.end");
            default -> Component.literal(dim.isEmpty() ? "-" : dim);
        };
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        int x = leftPos, y = topPos;
        PigmeeUi.drawWindow(graphics, x, y, WINDOW_WIDTH, WINDOW_HEIGHT);
        PigmeeUi.drawDivider(graphics, x + 118, y + 24, WINDOW_HEIGHT - 32);

        // Header bar title + quota badge (matching PigmeeBankScreen / PigmeeDimensionScreen)
        graphics.drawString(font, title, x + 8, y + 6, 0xffffffff, false);
        Component quota = text("quota", data.activeOwned(), data.maxOwned());
        graphics.drawString(font, quota, x + WINDOW_WIDTH - 8 - font.width(quota), y + 6, 0xfffceef3, false);

        // Left list header, page indicator, and view range caption
        graphics.drawString(font, text("list_header"), x + 8, y + 25, PigmeeUi.TEXT, false);
        int totalPages = Math.max(1, (data.entries().size() + PAGE_SIZE - 1) / PAGE_SIZE);
        String pageStr = (page + 1) + "/" + totalPages;
        graphics.drawString(font, pageStr, x + 60 - font.width(pageStr) / 2, y + 177, PigmeeUi.MUTED, false);
        Component rangeText = data.remoteViewEnabled() ? text("range_remote") : text("range_local");
        drawClipped(graphics, rangeText, x + 8, y + 219, 104, PigmeeUi.MUTED);

        // Right detail pane
        int rx = x + 126;
        var selected = findSelected();
        if (selected == null) {
            PigmeeUi.drawWell(graphics, rx, y + 25, 184, 178, PigmeeUi.SLOT);
            PigmeeUi.drawSlot(graphics, rx + 84, y + 38);
            graphics.renderItem(variantIcon(0), rx + 84, y + 38);
            Component emptyTitle = text("empty_title");
            graphics.drawString(font, emptyTitle, rx + 92 - font.width(emptyTitle) / 2, y + 64, PigmeeUi.TEXT, false);
            drawWrapped(graphics, text("empty_step_1"), rx + 8, y + 82, 168, PigmeeUi.MUTED);
            drawWrapped(graphics, text("empty_step_2"), rx + 8, y + 110, 168, PigmeeUi.MUTED);
            drawWrapped(graphics, text("empty_step_3"), rx + 8, y + 138, 168, PigmeeUi.MUTED);
        } else {
            // Identity header well + plushie icon slot
            PigmeeUi.drawWell(graphics, rx, y + 25, 184, 34, PigmeeUi.SLOT);
            PigmeeUi.drawSlot(graphics, rx + 5, y + 34);
            graphics.renderItem(variantIcon(selected.variant()), rx + 5, y + 34);
            drawClipped(graphics, Component.literal(selected.name()), rx + 28, y + 32, 150, PigmeeUi.TEXT);
            Component sub = Component.empty()
                    .append(variantLabel(selected.variant()))
                    .append(" · ")
                    .append(stateLabel(selected.state()));
            int subColor = "DEAD".equals(selected.state()) || "QUARANTINED".equals(selected.state())
                    ? PigmeeUi.ACCENT_TEXT
                    : PigmeeUi.MUTED;
            drawClipped(graphics, sub, rx + 28, y + 45, 150, subColor);

            // Health bar in the exact Tank fluid-bar well style
            PigmeeUi.drawWell(graphics, rx + 1, y + 65, 182, 12, PigmeeUi.WELL);
            float ratio = "DEAD".equals(selected.state())
                    ? 0.0F
                    : Math.clamp(selected.health() / Math.max(1.0F, selected.maxHealth()), 0.0F, 1.0F);
            int filled = Math.round(ratio * 182.0F);
            if (filled > 0) {
                graphics.fill(rx + 1, y + 65, rx + 1 + filled, y + 77, PigmeeUi.HEADER);
            }
            Component hpLabel = "DEAD".equals(selected.state())
                    ? text("hp_dead")
                    : text("hp_value", String.format(Locale.ROOT, "%.1f", selected.health()),
                            String.format(Locale.ROOT, "%.0f", selected.maxHealth()));
            graphics.drawString(font, hpLabel, rx + 92 - font.width(hpLabel) / 2, y + 67, 0xffffffff, false);

            // Info lines (same cadence as PigmeeBankScreen)
            drawClipped(graphics, text("info_dim", dimensionLabel(selected.dimension())), rx, y + 83, 184, PigmeeUi.TEXT);
            drawClipped(graphics, text("info_pos", selected.x(), selected.y(), selected.z()), rx, y + 95, 184, PigmeeUi.TEXT);
            Component ctrlLabel = switch (selected.controlMode()) {
                case PigmeeOverviewPacket.CONTROL_MANUAL -> text("ctrl.manual");
                case PigmeeOverviewPacket.CONTROL_AI -> text("ctrl.ai");
                default -> text("ctrl.none");
            };
            int ctrlColor = selected.controlMode() == PigmeeOverviewPacket.CONTROL_AI
                    ? PigmeeUi.ACCENT_TEXT
                    : PigmeeUi.MUTED;
            drawClipped(graphics, text("info_ctrl", ctrlLabel), rx, y + 107, 184, ctrlColor);

            Component remoteStatus = !data.holdingRemote()
                    ? text("remote.none")
                    : selected.actorId().equals(data.heldBoundActor())
                            ? text("remote.bound_this")
                            : data.heldBoundActor() != null
                                    ? text("remote.bound_other")
                                    : text("remote.unbound");
            drawClipped(graphics, text("info_remote", remoteStatus), rx, y + 119, 184, PigmeeUi.MUTED);

            if ("QUARANTINED".equals(selected.state())) {
                drawClipped(graphics, text("quarantined_hint"), rx, y + 132, 184, PigmeeUi.ACCENT_TEXT);
            } else if (!selected.detail().isEmpty()) {
                drawClipped(graphics, Component.literal(selected.detail()), rx, y + 132, 184, PigmeeUi.ACCENT_TEXT);
            }
        }

        // Bottom notice line
        if (localNotice != null && !localNotice.getString().isEmpty()) {
            int lineY = y + 212;
            for (var line : font.split(localNotice, 184)) {
                graphics.drawString(font, line, rx, lineY, PigmeeUi.ACCENT_TEXT, false);
                lineY += 10;
                if (lineY > y + 222) break;
            }
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        int rx = leftPos + 126;
        var selected = findSelected();
        if (selected != null && !selected.detail().isEmpty()
                && mouseX >= rx && mouseX <= rx + 184 && mouseY >= topPos + 130 && mouseY <= topPos + 142) {
            graphics.renderTooltip(font, font.split(Component.literal(selected.detail()), 220), mouseX, mouseY);
        }
    }

    private void drawClipped(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        String s = text.getString();
        if (font.width(s) > maxWidth) {
            s = font.plainSubstrByWidth(s, Math.max(4, maxWidth - font.width("…"))) + "…";
        }
        graphics.drawString(font, s, x, y, color, false);
    }

    private void drawWrapped(GuiGraphics graphics, Component text, int x, int y, int maxWidth, int color) {
        int lineY = y;
        for (var line : font.split(text, maxWidth)) {
            graphics.drawString(font, line, x, lineY, color, false);
            lineY += 10;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY < 0 && (page + 1) * PAGE_SIZE < data.entries().size()) {
            changePage(1);
            return true;
        }
        if (scrollY > 0 && page > 0) {
            changePage(-1);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!PigmeeClientKeybinds.OPEN_WORKSTATION_OVERVIEW.isUnbound()
                && PigmeeClientKeybinds.OPEN_WORKSTATION_OVERVIEW.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
