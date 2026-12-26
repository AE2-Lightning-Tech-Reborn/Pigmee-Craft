package com.moakiee.pigmeecraft.client.story;

import com.moakiee.pigmeecraft.client.gui.PigmeeButton;
import com.moakiee.pigmeecraft.client.gui.PigmeeUi;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.story.StoryPackets;
import com.moakiee.pigmeecraft.story.StoryPackets.Search;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.moakiee.pigmeecraft.client.story.BookScreen.text;

public final class FinderScreen extends Screen {
    private record Entry(String id, String label) {}
    private final List<Entry> biomes, structures;
    private final boolean teleport;
    private final PigmeeButton[] rows = new PigmeeButton[5];
    private int x, y, page;
    private boolean biome = true, pending;
    private EditBox input;
    private PigmeeButton previous, next, go, biomeTab, structureTab;
    private Component status;
    private String selected = "";

    FinderScreen(CompoundTag tag) {
        super(text("explore"));
        teleport = tag.getBoolean("Teleport");
        biomes = options(tag, "Biomes", "biome");
        structures = options(tag, "Structures", "structure");
        status = text(teleport ? "select" : "only");
    }

    private static List<Entry> options(CompoundTag tag, String list, String kind) {
        return tag.getList(list, Tag.TAG_STRING).stream().map(Tag::getAsString).sorted().map(id -> {
            var loc = ResourceLocation.parse(id);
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
        String key = data.getString("Status");
        if (data.contains("Pos")) {
            BlockPos pos = BlockPos.of(data.getLong("Pos"));
            status = key.equals("structureFound") ? text(key, pos.getX(), pos.getZ())
                    : text(key, pos.getX(), pos.getY(), pos.getZ());
        } else status = text(key);
        go.active = data.getBoolean("Teleport") && teleport;
        refresh();
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (!minecraft.player.isHolding(PigmeeFumos.WORLD_PIGMEE_ITEM.get())) onClose();
    }

    private PigmeeButton button(int left, int top, int width, Component label, Runnable run) {
        return addRenderableWidget(new PigmeeButton(x + left, y + top, width, 18, label, b -> run.run()));
    }

    @Override protected void init() {
        x = (width - 306) / 2;
        y = (height - 232) / 2;
        String filter = input == null ? "" : input.getValue();
        boolean ready = go != null && go.active;
        biomeTab = button(8, 23, 142, text("biomes"), () -> category(true));
        structureTab = button(156, 23, 142, text("structures"), () -> category(false));
        button(281, 2, 18, Component.literal("×"), this::onClose);
        input = addRenderableWidget(new EditBox(font, x + 9, y + 45, 288, 17, text("search")));
        input.setMaxLength(256);
        input.setHint(text("search"));
        input.setValue(filter);
        input.setResponder(v -> { page = 0; refresh(); });
        for (int i = 0; i < rows.length; i++) {
            int n = i;
            rows[i] = button(8, 65 + i * 19, 290, Component.empty(),
                    () -> request(biome ? Search.BIOME : Search.STRUCTURE, matches.get(page * 5 + n).id));
        }
        previous = button(8, 161, 43, Component.literal("<"), () -> { page--; refresh(); });
        next = button(255, 161, 43, Component.literal(">"), () -> { page++; refresh(); });
        go = button(8, 207, 290, text(teleport ? "go" : "only"), () -> request(Search.TELEPORT, ""));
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
        PacketDistributor.sendToServer(new StoryPackets.Request(kind, id));
        refresh();
    }

    private int pages;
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

    private List<Entry> matches = List.of();

    @Override public void render(GuiGraphics g, int mx, int my, float tick) {
        super.renderBackground(g, mx, my, tick);
        PigmeeUi.drawWindow(g, x, y, 306, 232);
        g.drawString(font, title, x + 9, y + 7, 0xffffffff, false);
        if (matches.isEmpty()) g.drawString(font, text("empty"), x + 10, y + 85, PigmeeUi.TEXT, false);
        String count = (page + 1) + " / " + pages;
        g.drawString(font, count, x + (306 - font.width(count)) / 2, y + 166, PigmeeUi.TEXT, false);
        g.drawString(font, font.plainSubstrByWidth(selected, 288), x + 10, y + 182, PigmeeUi.MUTED, false);
        g.drawString(font, status, x + 10, y + 194, PigmeeUi.ACCENT_TEXT, false);
        super.render(g, mx, my, tick);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float tick) {}
}
