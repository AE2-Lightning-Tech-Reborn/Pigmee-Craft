package com.moakiee.pigmeecraft.client.story;

import com.moakiee.pigmeecraft.client.gui.PigmeeButton;
import com.moakiee.pigmeecraft.client.gui.PigmeeUi;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.story.StoryPackets;
import com.moakiee.pigmeecraft.story.StoryPackets.Search;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.moakiee.pigmeecraft.client.story.BookScreen.text;

public final class FinderScreen extends Screen {
    private static final int W = 310, H = 234;
    private static final int LIST_BG = 0xffd0b8c0, STATUS_BG = 0xfffaf0ec;

    private record Entry(String id, String label) {}
    private final List<Entry> biomes, structures;
    private final boolean teleport;
    private final PigmeeButton[] rows = new PigmeeButton[5];
    private int x, y, page, pages = 1;
    private boolean biome = true, pending;
    private EditBox input;
    private PigmeeButton previous, next, go, biomeTab, structureTab;
    private Component status;
    private String selected = "";
    private List<Entry> matches = List.of();

    FinderScreen(CompoundTag tag) {
        super(text("explore"));
        teleport = tag.getBooleanOr("Teleport", false);
        biomes = options(tag, "Biomes", "biome");
        structures = options(tag, "Structures", "structure");
        status = text(teleport ? "select" : "only");
    }

    private static List<Entry> options(CompoundTag tag, String list, String kind) {
        return tag.getListOrEmpty(list).stream().map(value -> value.asString().orElse("")).sorted().map(id -> {
            var loc = Identifier.parse(id);
            String key = loc.toLanguageKey(kind);
            String fallback = loc.getNamespace().equals("minecraft") && kind.equals("structure")
                    ? Component.translatableWithFallback("story.pigmeecraft.structure." + loc.getPath(), loc.getPath()).getString()
                    : loc.getPath();
            String name = Component.translatableWithFallback(key, fallback).getString();
            return new Entry(id, name.equals(loc.getPath()) ? id : name + "  ·  " + id);
        }).toList();
    }

    void result(CompoundTag data) {
        pending = false;
        String key = data.getStringOr("Status", "");
        if (key.equals("arrived")) {
            onClose();
            return;
        }
        if (data.contains("TargetId")) {
            selected = data.getStringOr("TargetId", "");
        }
        if (data.contains("Pos")) {
            BlockPos pos = BlockPos.of(data.getLongOr("Pos", 0L));
            int dist = data.getIntOr("Dist", 0);
            status = key.equals("structureFound")
                    ? text("structureFound", pos.getX(), pos.getZ(), dist)
                    : text("found", pos.getX(), pos.getY(), pos.getZ(), dist);
        } else {
            status = text(key);
        }
        go.active = data.getBooleanOr("Teleport", false) && teleport;
        refresh();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (!minecraft.player.isHolding(PigmeeFumos.WORLD_PIGMEE_ITEM.get())) onClose();
    }

    private PigmeeButton button(int left, int top, int width, int height, Component label, Runnable run) {
        return addRenderableWidget(new PigmeeButton(x + left, y + top, width, height, label, b -> run.run()));
    }

    private PigmeeButton button(int left, int top, int width, Component label, Runnable run) {
        return button(left, top, width, 18, label, run);
    }

    @Override protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
        String filter = input == null ? "" : input.getValue();
        boolean ready = go != null && go.active;

        button(W - 19, 3, 15, 15, Component.literal("×"), this::onClose);
        biomeTab = button(8, 23, 144, text("biomes"), () -> category(true));
        structureTab = button(158, 23, 144, text("structures"), () -> category(false));

        input = addRenderableWidget(PigmeeUi.styledEditBox(font, x + 8, y + 45, 294, 256, text("search")));
        input.setHint(text("search").copy().withStyle(style -> style.withColor(0xffd9c2cb)));
        input.setValue(filter);
        input.setResponder(v -> { page = 0; refresh(); });

        for (int i = 0; i < rows.length; i++) {
            int n = i;
            rows[i] = button(11, 69 + i * 18, 288, 17, Component.empty(),
                    () -> request(biome ? Search.BIOME : Search.STRUCTURE, matches.get(page * 5 + n).id));
        }

        previous = button(8, 164, 40, 16, Component.literal("<"), () -> { page--; refresh(); });
        next = button(262, 164, 40, 16, Component.literal(">"), () -> { page++; refresh(); });
        go = button(8, 210, 294, 18, text(teleport ? "go" : "only"), () -> request(Search.TELEPORT, ""));
        go.active = ready;
        refresh();
    }

    private void category(boolean value) {
        biome = value;
        input.setValue("");
        page = 0;
        go.active = false;
        selected = "";
        status = text(teleport ? "select" : "only");
        refresh();
    }

    private void request(Search kind, String id) {
        if (pending) return;
        if (!id.isEmpty()) selected = id;
        go.active = false;
        pending = true;
        status = text("searching");
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Request(kind, id));
        refresh();
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (scrollY != 0 && pages > 1) {
            int target = Math.clamp(page + (scrollY < 0 ? 1 : -1), 0, pages - 1);
            if (target != page) {
                page = target;
                refresh();
                return true;
            }
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    private void refresh() {
        biomeTab.setHighlighted(biome);
        structureTab.setHighlighted(!biome);
        biomeTab.active = structureTab.active = !pending;
        String q = input.getValue().strip().toLowerCase(Locale.ROOT);
        var filtered = (biome ? biomes : structures).stream()
                .filter(e -> e.label.toLowerCase(Locale.ROOT).contains(q)).toList();
        pages = Math.max(1, (filtered.size() + 4) / 5);
        page = Math.clamp(page, 0, pages - 1);
        previous.active = page > 0;
        next.active = page + 1 < pages;
        go.setHighlighted(go.active);
        for (int i = 0; i < rows.length; i++) {
            int j = page * 5 + i;
            var row = rows[i];
            row.visible = j < filtered.size();
            if (row.visible) {
                var e = filtered.get(j);
                row.active = !pending;
                row.setMessage(Component.literal(e.label));
                row.setTooltip(Tooltip.create(Component.literal(e.label)));
                row.setHighlighted(e.id.equals(selected));
            }
        }
        matches = filtered;
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float tick) {
        super.extractBackground(g, mx, my, tick);
        PigmeeUi.drawWindow(g, x, y, W, H);
        g.text(font, title, x + 9, y + 6, 0xffffffff, false);

        PigmeeUi.drawWell(g, x + 8, y + 45, 294, 18, PigmeeUi.WELL);
        PigmeeUi.drawWell(g, x + 8, y + 67, 294, 93, LIST_BG);

        if (matches.isEmpty()) {
            var empty = text("empty");
            g.text(font, empty, x + (W - font.width(empty)) / 2, y + 110, PigmeeUi.TEXT, false);
        }

        String count = (page + 1) + " / " + pages + "  (" + matches.size() + ")";
        g.text(font, count, x + (W - font.width(count)) / 2, y + 168, PigmeeUi.TEXT, false);

        g.fill(x + 8, y + 183, x + W - 8, y + 206, PigmeeUi.SHADOW);
        g.fill(x + 9, y + 184, x + W - 9, y + 205, STATUS_BG);
        String bottomLine = status.getString();
        if (font.width(bottomLine) > 282) bottomLine = font.plainSubstrByWidth(bottomLine, 276) + "…";
        if (selected.isEmpty()) {
            g.text(font, bottomLine, x + 14, y + 190, PigmeeUi.ACCENT_TEXT, false);
        } else {
            String topLine = selected;
            if (font.width(topLine) > 282) topLine = font.plainSubstrByWidth(topLine, 276) + "…";
            g.text(font, topLine, x + 14, y + 185, PigmeeUi.MUTED, false);
            g.text(font, bottomLine, x + 14, y + 196, PigmeeUi.ACCENT_TEXT, false);
        }

        super.extractRenderState(g, mx, my, tick);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float tick) {}
}
