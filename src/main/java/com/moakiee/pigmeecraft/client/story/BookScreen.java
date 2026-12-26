package com.moakiee.pigmeecraft.client.story;

import com.moakiee.pigmeecraft.client.gui.PigmeeButton;
import com.moakiee.pigmeecraft.client.gui.PigmeeUi;
import com.moakiee.pigmeecraft.firework.PigmeeFireworks;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.story.Story;
import com.moakiee.pigmeecraft.story.StoryPackets;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.moakiee.pigmeecraft.story.Story.Action.*;
import static com.moakiee.pigmeecraft.story.Story.*;

public final class BookScreen extends Screen {
    private static final int INK = 0xff543544, ROSE = 0xff993b5b, PAPER = 0xfffff5e6;
    private static final String[] TABS = {"farm", "jobs", "tech", "memory", "cosmos", "album"};
    private int x, y, tab, batch, noticeTicks;
    private boolean gifted, confirming;
    private String notice = "";
    private Story s;

    static Component text(String key, Object... args) {
        return Component.translatable("story.pigmeecraft." + key, args);
    }

    private BookScreen(CompoundTag tag) {
        super(text("title"));
        update(tag);
    }

    public static void receive(StoryPackets.Snapshot packet) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var tag = packet.data();
        switch (packet.view()) {
            case BOOK -> mc.setScreen(new BookScreen(tag));
            case UPDATE -> {
                if (mc.screen instanceof BookScreen screen) {
                    screen.update(tag);
                    screen.rebuildWidgets();
                }
            }
            case FINDER, FIREWORK -> {
                var at = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(4));
                mc.level.createFireworks(at.x, at.y, at.z, 0, 0, 0,
                        List.of(PigmeeFireworks.displayStar().get(DataComponents.FIREWORK_EXPLOSION)));
                if (packet.view() == StoryPackets.View.FINDER) mc.setScreen(new FinderScreen(tag));
            }
            case RESULT -> {
                if (mc.screen instanceof FinderScreen screen) screen.result(tag);
            }
        }
    }

    private void update(CompoundTag tag) {
        s = Story.load(tag);
        gifted = tag.getBoolean("Gift");
        if (!tag.getString("Notice").isEmpty()) {
            notice = tag.getString("Notice");
            noticeTicks = 100;
            if (notice.equals("finish")) {
                var mc = Minecraft.getInstance();
                var at = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(7));
                mc.level.createFireworks(at.x, at.y, at.z, 0, 0, 0,
                        List.of(PigmeeFireworks.displayStar().get(DataComponents.FIREWORK_EXPLOSION)));
            }
        }
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (noticeTicks > 0) noticeTicks--;
        if (!minecraft.player.isHolding(PigmeeItems.STORY_BOOK.get())) onClose();
    }

    private PigmeeButton button(int left, int top, int width, Component label, Runnable run) {
        return addRenderableWidget(new PigmeeButton(x + left, y + top, width, 18, label, b -> run.run()));
    }

    private void move(Action action, int index) {
        PacketDistributor.sendToServer(new StoryPackets.Move(action, index, batch));
    }

    private PigmeeButton row(int index, Component label, Component tip, boolean enabled, Runnable action) {
        var b = button(144, 48 + index * 22, 160, label, action);
        b.active = enabled;
        b.setTooltip(Tooltip.create(label.copy().append("\n").append(tip)));
        return b;
    }

    @Override protected void init() {
        x = (width - 316) / 2;
        y = (height - 230) / 2;
        button(291, 5, 18, Component.literal("×"), this::onClose);
        if (s.waiting()) {
            button(144, 177, 160, text(s.sent ? "endless" : "send"), () -> move(s.sent ? CONTINUE : SEND, 0));
            return;
        }
        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            var b = button(8 + i * 50, 204, 49, text(TABS[i]), () -> {
                tab = n;
                confirming = false;
                rebuildWidgets();
            });
            b.setHighlighted(tab == i);
            b.active = switch (i) {
                case 1 -> s.village();
                case 2 -> s.science();
                case 3 -> s.science() || s.pages > 0;
                case 4 -> s.pages > 0;
                default -> true;
            };
            if (!b.active) b.setTooltip(Tooltip.create(text("lock" + n)));
        }
        if (tab == 0) {
            for (int i = 0; i < 6; i++) {
                int n = i;
                int count = s.affordable(i, BATCH[batch]);
                boolean unlocked = i != 5 || s.village();
                var price = s.price(i, count);
                var label = text("buy", text("facility" + i), s.bought[i], Math.max(1, count), price);
                row(i, unlocked ? label : text("lock1"), text("effect" + i), unlocked && count > 0, () -> move(BUY, n));
            }
            button(144, 180, 94, text("pick"), () -> move(PICK, 0));
            button(241, 180, 63, Component.literal(batch < 3 ? "×" + BATCH[batch] : "MAX"), () -> {
                batch = (batch + 1) % BATCH.length;
                rebuildWidgets();
            });
        } else if (tab == 1) {
            for (int i = 0; i < 6; i++) {
                int n = i;
                for (int sign : new int[]{-1, 1}) {
                    var b = button(sign == 1 ? 284 : 144, 48 + i * 22, 20, Component.literal(sign == 1 ? "+" : "−"),
                            () -> PacketDistributor.sendToServer(new StoryPackets.Move(JOB, n, sign)));
                    b.setTooltip(Tooltip.create(text("jobTip" + n)));
                    b.active = sign == 1 ? s.jobs[n] < 20 : s.jobs[n] > 0;
                }
            }
        } else if (tab == 2) {
            if (s.tech < RESEARCH.length) {
                int price = RESEARCH[s.tech];
                row(0, text("study", text("research" + s.tech), price), text("studyTip" + s.tech),
                        s.wisdom >= price, () -> move(STUDY, 0));
            }
            row(3, text("colors", s.colors, s.colors == 16 ? "MAX" : "1e" + s.colorPrice()),
                    text("colorTip"), s.tech >= 5 && s.colors < 16 && s.wisdom >= s.colorPrice(), () -> move(COLOR, 0));
            row(5, text(s.pausedAuto ? "resume" : "pause"), text("autoTip"), s.automation, () -> move(AUTO, 0));
        } else if (tab == 3) {
            if (!confirming) {
                for (int i = 0; i < 6; i++) {
                    int n = i;
                    row(i, text("perk", text("perk" + i), s.perks[i], s.perks[i] == 5 ? "MAX" : number(s.perkPrice(i))),
                            text("perkTip" + i), s.perks[i] < 5 && s.memories >= s.perkPrice(i), () -> move(PERK, n));
                }
                row(6, s.canTurn() ? text("turn", number(s.memoryGain())) : text("turnLock"), text("reset"), s.canTurn(),
                        () -> { confirming = true; rebuildWidgets(); });
            } else {
                row(5, text("turn", number(s.memoryGain())), text("reset"), s.canTurn(),
                        () -> { confirming = false; tab = 0; move(TURN, 0); });
                row(6, text("cancel"), text("cancel"), true, () -> { confirming = false; rebuildWidgets(); });
            }
        } else if (tab == 4) {
            row(0, text("world", number(s.worldCount()), number(s.worldPrice())), text("worldTip"),
                    s.worlds < 100 && s.memories >= s.worldPrice(), () -> move(WORLD, 0));
            row(1, text("universe", s.universes, number(s.universePrice())), text("universeTip"),
                    s.universes < 100 && s.memories >= s.universePrice(), () -> move(UNIVERSE, 0));
            if (s.laws < LAWS.length) {
                row(3, text("law", text("law" + s.laws), LAWS[s.laws]), text("lawTip" + s.laws),
                        s.memories >= LAWS[s.laws], () -> move(LAW, 0));
            }
        }
    }

    private void line(GuiGraphics g, int left, int top, int max, Component label, int color) {
        String str = label.getString();
        if (font.width(str) > max) str = font.plainSubstrByWidth(str, max - font.width("…")) + "…";
        g.drawString(font, str, x + left, y + top, color, false);
    }

    private void paragraph(GuiGraphics g, int top, Component c) {
        g.drawWordWrap(font, c, x + 148, y + top, 154, INK);
    }

    private void landscape(GuiGraphics g) {
        int a = x + 12, b = y + 31;
        g.fillGradient(a, b, a + 116, b + 62, 0xff8fc8db, 0xffffe4bd);
        g.fill(a + 92, b + 7, a + 105, b + 20, 0xffffefb0);
        g.fill(a + 10, b + 13, a + 34, b + 17, 0xfffff5ed);
        g.fill(a + 16, b + 10, a + 28, b + 15, 0xfffff5ed);
        for (int i = 0; i < 29; i++) {
            int h = (int) (5 * Math.cos(i * .33));
            g.fill(a + i * 4, b + 39 + h, a + i * 4 + 4, b + 57, 0xff8db68c);
        }
        g.fill(a, b + 49, a + 116, b + 62, 0xffabc774);
        if (s.homes > 0) cottage(g, a + 4, b + 30, false);
        if (s.village()) g.renderItem(new ItemStack(Items.OAK_SAPLING), a + 98, b + 34);
        if (s.science()) cottage(g, a + 80, b + 24, true);
        g.pose().pushPose();
        g.pose().translate(a + (s.population >= 2 ? 20 : 42), b + 22, 0);
        g.pose().scale(2, 2, 1);
        g.renderItem(PigmeeFumos.PIGMEE_FUMO_ITEM.get().getDefaultInstance(), 0, 0);
        if (s.population >= 2) {
            g.renderItem(PigmeeFumos.PIGMEE_FUMO_ITEM.get().getDefaultInstance(), 16, 0);
        }
        g.pose().popPose();
    }

    private static void cottage(GuiGraphics g, int a, int b, boolean academy) {
        int roof = academy ? 0xff55708a : 0xffaf5862;
        g.fill(a + 2, b + 6, a + 19, b + 18, 0xff98604d);
        g.fill(a + 3, b + 7, a + 18, b + 17, 0xffffd59c);
        g.fill(a + 5, b + 10, a + 9, b + 14, 0xff78a8b1);
        g.fill(a + 12, b + 10, a + 16, b + 18, 0xff935549);
        for (int i = 0; i < 4; i++) g.fill(a + 2 * i, b + 6 - 2 * i, a + 21 - 2 * i, b + 8 - 2 * i, roof);
        if (academy) {
            g.fill(a + 10, b - 6, a + 11, b, INK);
            g.fill(a + 11, b - 6, a + 16, b - 3, 0xffe56986);
        }
    }

    private void mosaic(GuiGraphics g) {
        for (int i = 0; i < 256; i++) {
            int u = i % 16, v = i / 16;
            int c = 0xff879eba;
            if (u >= 2 && u < 14 && v >= 2 && v < 14) c = 0xfff8b5b5;
            if (v >= 6 && v <= 7 && (u == 4 || u == 11)) c = INK;
            if (u >= 5 && u <= 10 && v >= 8 && v <= 11) c = 0xffed8b93;
            if (v >= 9 && v <= 10 && (u == 6 || u == 9)) c = ROSE;
            int a = x + 22 + u * 6, b = y + 30 + v * 6;
            g.fill(a, b, a + 5, b + 5, ((i * 73) & 255) < (int) s.tiles ? c : 0xffdfd0cb);
        }
    }

    private Component goal() {
        if (s.pages == 0 && s.population < 2) return text("intro");
        if (!s.village()) return text("lock1");
        if (!s.science()) return text("lock2");
        if (s.pages == 0) return text(s.tech < 7 ? "goalTech" : "goalTurn");
        return text(s.laws < 4 ? "goalWorld" : s.sent ? "endless" : "goalMap");
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.renderBackground(g, mx, my, partialTick);
        PigmeeUi.drawWindow(g, x, y, 316, 230);
        g.fill(x + 5, y + 24, x + 311, y + 201, PAPER);
        PigmeeUi.drawDivider(g, x + 135, y + 24, 177);
        line(g, 10, 7, 274, text("header", title, s.chapter(), text("chapter" + s.chapter()), s.pages + 1), 0xffffffff);
        boolean map = s.waiting() || tab == 4 || tab == 5;
        if (map) mosaic(g);
        else landscape(g);
        int start = map ? 132 : 100;
        line(g, 11, start, 120, text("carrots", format(s.carrots)), INK);
        line(g, 11, start + 13, 120, text("rate", s.waiting() ? "0" : format(s.rate() + Math.log10(s.speed()))), ROSE);
        line(g, 11, start + 26, 120, text("population", number(s.population)), INK);
        if (!map) {
            line(g, 11, start + 39, 120, text("homes", number(s.homes)), INK);
            if (s.science()) line(g, 11, start + 52, 120, text("wisdom", format(s.wisdom)), INK);
        }
        g.drawWordWrap(font, noticeTicks > 0 ? text(notice) : s.waiting() ? text("map", 256) : goal(),
                x + 11, y + 171, 119, ROSE);
        if (s.waiting()) {
            line(g, 146, 32, 158, text(s.sent ? "itWasYou" : "order"), ROSE);
            paragraph(g, 54, text(s.sent ? gifted ? "ending" : "alternate" : "letter"));
            if (s.sent) g.renderItem(PigmeeFumos.WORLD_PIGMEE_ITEM.get().getDefaultInstance(), x + 215, y + 145);
        } else {
            Component heading = switch (tab) {
                case 1 -> text(s.strike > 0 ? "strike" : "weights");
                case 2 -> text("wisdom", format(s.wisdom));
                case 3, 4 -> text("memories", number(s.memories));
                case 5 -> text("badges", Integer.bitCount(s.badges));
                default -> text("prices");
            };
            line(g, 146, 32, 158, heading, ROSE);
            if (tab == 1) {
                for (int i = 0; i < 6; i++) line(g, 168, 53 + i * 22, 114, text("job", text("job" + i),
                        s.jobs[i], Math.round(100 * s.share(i))), INK);
                paragraph(g, 180, text("jobHelp"));
            } else if (tab == 2) {
                paragraph(g, 72, text(s.tech == RESEARCH.length ? "complete" : "studyTip" + s.tech));
                for (int i = 0; i < 16; i++) g.fill(x + 144 + 10 * i, y + 138, x + 153 + 10 * i, y + 147,
                        i < s.colors ? DyeColor.byId(i).getTextureDiffuseColor() | 0xff000000 : 0xffead9d4);
                line(g, 146, 184, 158, text("progress", s.tech), INK);
            } else if (tab == 3 && confirming) paragraph(g, 60, text("reset"));
            else if (tab == 4 || tab == 5) {
                if (tab == 4) {
                    line(g, 146, 98, 158, text("income", s.memoryRate() < 1e5 ? Double.toString(Math.round(100 * s.memoryRate()) / 100.0)
                            : number(s.memoryRate())), INK);
                    paragraph(g, 139, text("lawTip" + s.laws));
                } else {
                    for (int i = 0; i < 10; i++) line(g, 148, 48 + 13 * i, 152,
                            s.badge(i) ? text("badge" + i) : Component.literal("???"), s.badge(i) ? INK : 0xffa58d91);
                }
                line(g, 146, 184, 158, text("map", (int) s.tiles), ROSE);
            }
        }
        super.render(g, mx, my, partialTick);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float tick) {}
}
