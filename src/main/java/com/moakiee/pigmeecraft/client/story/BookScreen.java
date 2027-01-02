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
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.network.PacketDistributor;

import static com.moakiee.pigmeecraft.story.Story.Action.*;
import static com.moakiee.pigmeecraft.story.Story.*;

public final class BookScreen extends Screen {
    private static final int W = 320, H = 234;
    private static final int INK = 0xff543544, ROSE = 0xff993b5b, PAPER = 0xfffff5e6;
    private static final int FRAME = 0xffb99ea7, PLATE_BORDER = 0xffcbb4ba, RULE = 0xffe6d4ca;
    private static final int CARD_BG = 0xfff5e8df, BAR_BG = 0xffe9d8cf, BAR_FILL = 0xffc66c8e;
    private static final String[] TABS = {"farm", "jobs", "tech", "memory", "cosmos", "album"};

    private int x, y, tab, batch, noticeTicks;
    private boolean gifted, confirming, reviewingEnding;
    private Component noticeText = Component.empty();
    private Story s;
    private String layoutKey = "";

    private final PigmeeButton[] tabBtns = new PigmeeButton[TABS.length];
    private final PigmeeButton[] farmBtns = new PigmeeButton[6];
    private final PigmeeButton[] perkBtns = new PigmeeButton[6];
    private final PigmeeButton[] jobMinus = new PigmeeButton[6];
    private final PigmeeButton[] jobPlus = new PigmeeButton[6];
    private PigmeeButton pickBtn, batchBtn, balanceBtn, studyBtn, colorsBtn, autoBtn;
    private PigmeeButton turnBtn, confirmTurnBtn, cancelTurnBtn;
    private PigmeeButton worldBtn, universeBtn, lawBtn, reviewBtn, endingBtn;

    static Component text(String key, Object... args) {
        return Component.translatable("story.pigmeecraft." + key, args);
    }

    private BookScreen(CompoundTag tag) {
        super(text("title"));
        update(tag, true);
    }

    public static void receive(StoryPackets.Snapshot packet) {
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        var tag = packet.data();
        switch (packet.view()) {
            case BOOK -> {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.0F, 0.7F));
                mc.setScreen(new BookScreen(tag));
            }
            case UPDATE -> {
                if (mc.screen instanceof BookScreen screen) {
                    screen.update(tag, false);
                    if (!screen.currentLayoutKey().equals(screen.layoutKey)) screen.rebuildWidgets();
                    else screen.refreshWidgets();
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

    private void update(CompoundTag tag, boolean opening) {
        s = Story.load(tag);
        gifted = tag.getBoolean("Gift");
        if (s.waiting()) reviewingEnding = false;
        var mc = Minecraft.getInstance();
        int offline = tag.getInt("Offline");
        String notice = tag.getString("Notice");
        if (opening && offline > 0) {
            noticeText = text("offline", formatDuration(offline));
            noticeTicks = 140;
        } else if (!notice.isEmpty()) {
            noticeText = text(notice);
            noticeTicks = 120;
            if (notice.equals("finish")) {
                var at = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(7));
                mc.level.createFireworks(at.x, at.y, at.z, 0, 0, 0,
                        List.of(PigmeeFireworks.displayStar().get(DataComponents.FIREWORK_EXPLOSION)));
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.7F));
            } else if (notice.equals("friend") || notice.equals("math")) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.15F, 0.5F));
            }
        } else if (tag.contains("NewBadge")) {
            int badge = tag.getInt("NewBadge");
            if (badge >= 0 && badge < 10) {
                noticeText = text("badgeUnlock", text("badge" + badge));
                noticeTicks = 120;
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.25F, 0.55F));
            }
        }
    }

    private static Component formatDuration(int seconds) {
        int mins = Math.max(1, (seconds + 30) / 60);
        if (mins < 60) return text("mins", mins);
        int h = mins / 60, m = mins % 60;
        return m == 0 ? text("hours", h) : text("hoursMins", h, m);
    }

    private boolean showingEnding() {
        return s.waiting() || reviewingEnding;
    }

    private String currentLayoutKey() {
        if (showingEnding()) return "end:" + s.waiting() + ":" + s.sent + ":" + reviewingEnding;
        return "tab:" + tab + ":" + confirming + ":" + (s.tech < RESEARCH.length)
                + ":" + (s.laws < LAWS.length) + ":" + (s.sent && s.endless);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (noticeTicks > 0) noticeTicks--;
        if (!minecraft.player.isHolding(PigmeeItems.STORY_BOOK.get())) onClose();
    }

    private PigmeeButton button(int left, int top, int width, int height, Component label, Runnable run) {
        return addRenderableWidget(new PigmeeButton(x + left, y + top, width, height, label, b -> run.run()));
    }

    private PigmeeButton button(int left, int top, int width, Component label, Runnable run) {
        return button(left, top, width, 18, label, run);
    }

    private void move(Action action, int index) {
        PacketDistributor.sendToServer(new StoryPackets.Move(action, index, batch));
    }

    private void clearRefs() {
        for (int i = 0; i < TABS.length; i++) tabBtns[i] = null;
        for (int i = 0; i < 6; i++) farmBtns[i] = perkBtns[i] = jobMinus[i] = jobPlus[i] = null;
        pickBtn = batchBtn = balanceBtn = studyBtn = colorsBtn = autoBtn = null;
        turnBtn = confirmTurnBtn = cancelTurnBtn = null;
        worldBtn = universeBtn = lawBtn = reviewBtn = endingBtn = null;
    }

    @Override protected void init() {
        x = (width - W) / 2;
        y = (height - H) / 2;
        clearRefs();
        layoutKey = currentLayoutKey();

        button(W - 19, 3, 15, 15, Component.literal("×"), this::onClose);

        if (showingEnding()) {
            endingBtn = button(147, 182, 162, Component.empty(), () -> {
                if (reviewingEnding) {
                    reviewingEnding = false;
                    rebuildWidgets();
                } else {
                    move(s.sent ? CONTINUE : SEND, 0);
                }
            });
            refreshWidgets();
            return;
        }

        for (int i = 0; i < TABS.length; i++) {
            int n = i;
            tabBtns[i] = button(5 + i * 52, 210, 50, text(TABS[i]), () -> {
                if (tab == n && !confirming) return;
                tab = n;
                confirming = false;
                rebuildWidgets();
            });
        }

        if (tab == 0) {
            for (int i = 0; i < 6; i++) {
                int n = i;
                farmBtns[i] = button(147, 46 + i * 22, 162, Component.empty(), () -> move(BUY, n));
            }
            pickBtn = button(147, 182, 98, text("pick"), () -> move(PICK, 0));
            batchBtn = button(249, 182, 60, Component.empty(), () -> {
                batch = (batch + 1) % BATCH.length;
                refreshWidgets();
            });
        } else if (tab == 1) {
            for (int i = 0; i < 6; i++) {
                int n = i;
                jobMinus[i] = button(147, 46 + i * 22, 18, Component.literal("−"),
                        () -> PacketDistributor.sendToServer(new StoryPackets.Move(JOB, n, -1)));
                jobPlus[i] = button(291, 46 + i * 22, 18, Component.literal("+"),
                        () -> PacketDistributor.sendToServer(new StoryPackets.Move(JOB, n, 1)));
            }
            balanceBtn = button(263, 182, 46, text("balance"),
                    () -> PacketDistributor.sendToServer(new StoryPackets.Move(JOB, 0, 0)));
            balanceBtn.setTooltip(Tooltip.create(text("balanceTip")));
        } else if (tab == 2) {
            if (s.tech < RESEARCH.length) {
                studyBtn = button(147, 46, 162, Component.empty(), () -> move(STUDY, 0));
            }
            colorsBtn = button(147, 102, 162, Component.empty(), () -> move(COLOR, 0));
            autoBtn = button(147, 144, 162, Component.empty(), () -> move(AUTO, 0));
        } else if (tab == 3) {
            if (!confirming) {
                for (int i = 0; i < 6; i++) {
                    int n = i;
                    perkBtns[i] = button(147, 46 + i * 21, 162, Component.empty(), () -> move(PERK, n));
                }
                turnBtn = button(147, 182, 162, Component.empty(), () -> {
                    confirming = true;
                    rebuildWidgets();
                });
            } else {
                confirmTurnBtn = button(147, 158, 162, Component.empty(), () -> {
                    confirming = false;
                    tab = 0;
                    move(TURN, 0);
                });
                cancelTurnBtn = button(147, 182, 162, text("cancel"), () -> {
                    confirming = false;
                    rebuildWidgets();
                });
            }
        } else if (tab == 4) {
            worldBtn = button(147, 46, 162, Component.empty(), () -> move(WORLD, 0));
            universeBtn = button(147, 68, 162, Component.empty(), () -> move(UNIVERSE, 0));
            if (s.laws < LAWS.length) {
                lawBtn = button(147, 108, 162, Component.empty(), () -> move(LAW, 0));
            }
        } else if (tab == 5 && s.sent && s.endless) {
            reviewBtn = button(147, 182, 162, text("reviewEnding"), () -> {
                reviewingEnding = true;
                rebuildWidgets();
            });
        }
        refreshWidgets();
    }

    private void refreshWidgets() {
        if (showingEnding()) {
            if (endingBtn != null) {
                endingBtn.setMessage(reviewingEnding ? text("backAlbum") : text(s.sent ? "endless" : "send"));
                endingBtn.setHighlighted(!s.sent || reviewingEnding);
                endingBtn.active = true;
            }
            return;
        }

        for (int i = 0; i < TABS.length; i++) {
            var b = tabBtns[i];
            if (b == null) continue;
            b.setHighlighted(tab == i);
            b.active = switch (i) {
                case 1 -> s.village();
                case 2 -> s.science();
                case 3 -> s.science() || s.pages > 0;
                case 4 -> s.pages > 0;
                default -> true;
            };
            b.setTooltip(b.active ? null : Tooltip.create(text("lock" + i)));
        }

        if (tab == 0) {
            for (int i = 0; i < 6; i++) {
                var b = farmBtns[i];
                if (b == null) continue;
                int count = s.affordable(i, BATCH[batch]);
                boolean unlocked = i != 5 || s.village();
                var price = s.price(i, count);
                var label = unlocked
                        ? text("buy", text("facility" + i), s.bought[i], Math.max(1, count), price)
                        : text("lock1");
                b.setMessage(label);
                b.active = unlocked && count > 0;
                var tip = label.copy().append("\n").append(text("effect" + i));
                if (unlocked) {
                    int mult = s.facilityMultiplier(i);
                    int next = s.nextMilestone(i);
                    tip.append("\n").append(next > 0
                            ? text("milestone", mult, next)
                            : text("milestoneMax", mult));
                }
                b.setTooltip(Tooltip.create(tip));
            }
            if (batchBtn != null) {
                batchBtn.setMessage(Component.literal(batch < 3 ? "×" + BATCH[batch] : "MAX"));
            }
        } else if (tab == 1) {
            for (int i = 0; i < 6; i++) {
                var tip = Tooltip.create(text("jobTip" + i));
                if (jobMinus[i] != null) {
                    jobMinus[i].active = s.jobs[i] > 0;
                    jobMinus[i].setTooltip(tip);
                }
                if (jobPlus[i] != null) {
                    jobPlus[i].active = s.jobs[i] < 20;
                    jobPlus[i].setTooltip(tip);
                }
            }
        } else if (tab == 2) {
            if (studyBtn != null && s.tech < RESEARCH.length) {
                int price = RESEARCH[s.tech];
                var label = text("study", text("research" + s.tech), price);
                studyBtn.setMessage(label);
                studyBtn.active = s.wisdom >= price;
                studyBtn.setHighlighted(studyBtn.active);
                studyBtn.setTooltip(Tooltip.create(label.copy().append("\n").append(text("studyTip" + s.tech))));
            }
            if (colorsBtn != null) {
                Component label = s.tech < 5
                        ? text("colorsLocked")
                        : text("colors", s.colors, s.colors == 16 ? "MAX" : "1e" + s.colorPrice());
                colorsBtn.setMessage(label);
                colorsBtn.active = s.tech >= 5 && s.colors < 16 && s.wisdom >= s.colorPrice();
                colorsBtn.setTooltip(Tooltip.create(label.copy().append("\n").append(text("colorTip"))));
            }
            if (autoBtn != null) {
                var label = text(s.pausedAuto ? "resume" : "pause");
                autoBtn.setMessage(label);
                autoBtn.active = s.automation;
                int interval = 6 - s.perks[2];
                int step = 1 + s.perks[2] * 2;
                var tip = text("autoTip", interval, step);
                if (s.perks[3] > 0) tip = tip.copy().append("\n").append(text("autoStudyNote"));
                autoBtn.setTooltip(Tooltip.create(tip));
            }
        } else if (tab == 3) {
            if (!confirming) {
                for (int i = 0; i < 6; i++) {
                    var b = perkBtns[i];
                    if (b == null) continue;
                    var label = text("perk", text("perk" + i), s.perks[i],
                            s.perks[i] == 5 ? "MAX" : number(s.perkPrice(i)));
                    b.setMessage(label);
                    b.active = s.perks[i] < 5 && s.memories >= s.perkPrice(i);
                    b.setTooltip(Tooltip.create(label.copy().append("\n").append(text("perkTip" + i))));
                }
                if (turnBtn != null) {
                    var label = s.canTurn() ? text("turn", number(s.memoryGain())) : text("turnLock");
                    turnBtn.setMessage(label);
                    turnBtn.active = s.canTurn();
                    turnBtn.setHighlighted(s.canTurn());
                    turnBtn.setTooltip(Tooltip.create(text("reset")));
                }
            } else if (confirmTurnBtn != null) {
                confirmTurnBtn.setMessage(text("turn", number(s.memoryGain())));
                confirmTurnBtn.active = s.canTurn();
                confirmTurnBtn.setHighlighted(s.canTurn());
            }
        } else if (tab == 4) {
            if (worldBtn != null) {
                var cost = s.worlds >= 100 ? "MAX" : number(s.worldPrice());
                var label = text("world", number(s.worldCount()), cost);
                worldBtn.setMessage(label);
                worldBtn.active = s.worlds < 100 && s.memories >= s.worldPrice();
                var tip = text("worldTip").copy().append("\n")
                        .append(text("worldDetail", s.worlds, number(s.replicas)));
                worldBtn.setTooltip(Tooltip.create(tip));
            }
            if (universeBtn != null) {
                var cost = s.universes >= 100 ? "MAX" : number(s.universePrice());
                var label = text("universe", s.universes, cost);
                universeBtn.setMessage(label);
                universeBtn.active = s.universes < 100 && s.memories >= s.universePrice();
                universeBtn.setTooltip(Tooltip.create(label.copy().append("\n").append(text("universeTip"))));
            }
            if (lawBtn != null && s.laws < LAWS.length) {
                var label = text("law", text("law" + s.laws), LAWS[s.laws]);
                lawBtn.setMessage(label);
                lawBtn.active = s.memories >= LAWS[s.laws];
                lawBtn.setHighlighted(lawBtn.active);
                lawBtn.setTooltip(Tooltip.create(label.copy().append("\n").append(text("lawTip" + s.laws))));
            }
        }
    }

    private void line(GuiGraphics g, int left, int top, int max, Component label, int color) {
        String str = label.getString();
        if (font.width(str) > max) str = font.plainSubstrByWidth(str, Math.max(4, max - font.width("…"))) + "…";
        g.drawString(font, str, x + left, y + top, color, false);
    }

    private void progressBar(GuiGraphics g, int left, int top, int width, int height, double ratio) {
        int x0 = x + left, y0 = y + top;
        g.fill(x0, y0, x0 + width, y0 + height, PLATE_BORDER);
        g.fill(x0 + 1, y0 + 1, x0 + width - 1, y0 + height - 1, BAR_BG);
        int fill = (int) Math.round((width - 2) * Math.clamp(ratio, 0, 1));
        if (fill > 0) g.fill(x0 + 1, y0 + 1, x0 + 1 + fill, y0 + height - 1, BAR_FILL);
    }

    private void landscape(GuiGraphics g) {
        g.fill(x + 12, y + 29, x + 132, y + 93, PLATE_BORDER);
        int a = x + 13, b = y + 30;
        g.fillGradient(a, b, a + 118, b + 62, 0xff8fc8db, 0xffffe4bd);
        g.fill(a + 94, b + 7, a + 107, b + 20, 0xffffefb0);
        g.fill(a + 10, b + 13, a + 34, b + 17, 0xfffff5ed);
        g.fill(a + 16, b + 10, a + 28, b + 15, 0xfffff5ed);
        for (int i = 0; i < 29; i++) {
            int h = (int) (5 * Math.cos(i * .33));
            g.fill(a + i * 4, b + 39 + h, a + i * 4 + 4, b + 57, 0xff8db68c);
        }
        g.fill(a + 116, b + 39, a + 118, b + 57, 0xff8db68c);
        g.fill(a, b + 49, a + 118, b + 62, 0xffabc774);
        if (s.homes > 0) cottage(g, a + 4, b + 30, false);
        if (s.village()) g.renderItem(new ItemStack(Items.OAK_SAPLING), a + 99, b + 34);
        if (s.science()) cottage(g, a + 81, b + 24, true);
        g.pose().pushPose();
        g.pose().translate(a + (s.population >= 2 ? 21 : 43), b + 22, 0);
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
        g.fill(x + 23, y + 29, x + 122, y + 128, PLATE_BORDER);
        g.fill(x + 24, y + 30, x + 121, y + 127, 0xfff7eadc);
        int lit = Math.min(ALL, (int) s.tiles);
        for (int i = 0; i < 256; i++) {
            int u = i % 16, v = i / 16;
            int c = 0xff879eba;
            if (u >= 2 && u < 14 && v >= 2 && v < 14) c = 0xfff8b5b5;
            if (v >= 6 && v <= 7 && (u == 4 || u == 11)) c = INK;
            if (u >= 5 && u <= 10 && v >= 8 && v <= 11) c = 0xffed8b93;
            if (v >= 9 && v <= 10 && (u == 6 || u == 9)) c = ROSE;
            int a = x + 25 + u * 6, b = y + 31 + v * 6;
            g.fill(a, b, a + 5, b + 5, ((i * 73) & 255) < lit ? c : 0xffdfd0cb);
        }
    }

    private Component goal() {
        if (s.pages == 0 && s.population < 2) return text("intro");
        if (!s.village()) return text("lock1");
        if (!s.science()) return text("lock2");
        if (s.pages == 0) return text(s.tech < 7 ? "goalTech" : "goalTurn");
        return text(s.laws < 4 ? "goalWorld" : s.sent ? "goalEndless" : "goalMap");
    }

    @Override public void render(GuiGraphics g, int mx, int my, float partialTick) {
        super.renderBackground(g, mx, my, partialTick);
        PigmeeUi.drawWindow(g, x, y, W, H);
        g.fill(x + 5, y + 23, x + W - 5, y + 206, FRAME);
        g.fill(x + 6, y + 24, x + W - 6, y + 205, PAPER);
        PigmeeUi.drawDivider(g, x + 139, y + 24, 181);

        line(g, 9, 6, 284, text("header", title, s.chapter(), text("chapter" + s.chapter()), s.pages + 1), 0xffffffff);

        boolean map = showingEnding() || tab == 4 || tab == 5;
        if (map) mosaic(g);
        else landscape(g);

        int start = map ? 132 : 98;
        int step = map ? 11 : 12;
        line(g, 12, start, 121, text("carrots", format(s.carrots)), INK);
        line(g, 12, start + step, 121,
                text("rate", s.waiting() ? "0" : formatRate(s.rate() + Math.log10(s.speed()))), ROSE);
        line(g, 12, start + step * 2, 121, text("population", number(s.population)), INK);
        if (!map) {
            line(g, 12, start + step * 3, 121, text("homes", number(s.homes)), INK);
            if (s.science()) line(g, 12, start + step * 4, 121, text("wisdom", format(s.wisdom)), INK);
        }

        g.fill(x + 12, y + 166, x + 132, y + 167, RULE);
        Component bottomNote = noticeTicks > 0 ? noticeText : s.waiting() ? text("map", 256) : goal();
        g.drawWordWrap(font, bottomNote, x + 12, y + 171, 121, ROSE);

        Component hoverTip = null;

        if (showingEnding()) {
            boolean orderPending = !s.sent && s.waiting();
            line(g, 147, 30, 162, text(orderPending ? "order" : "itWasYou"), ROSE);
            g.fill(x + 147, y + 41, x + 309, y + 42, RULE);
            g.drawWordWrap(font, text(orderPending ? "letter" : gifted ? "ending" : "alternate"),
                    x + 147, y + 48, 162, INK);
            if (!orderPending) {
                g.fill(x + 206, y + 126, x + 250, y + 170, PLATE_BORDER);
                g.fill(x + 207, y + 127, x + 249, y + 169, CARD_BG);
                g.pose().pushPose();
                g.pose().translate(x + 212, y + 132, 0);
                g.pose().scale(2, 2, 1);
                g.renderItem(PigmeeFumos.WORLD_PIGMEE_ITEM.get().getDefaultInstance(), 0, 0);
                g.pose().popPose();
            }
            var footer = text("epilogueFooter");
            g.drawString(font, footer, x + (W - font.width(footer)) / 2, y + 215, PigmeeUi.MUTED, false);
        } else {
            Component heading = switch (tab) {
                case 1 -> text(s.strike > 0 ? "strike" : "weights");
                case 2 -> text("wisdom", format(s.wisdom));
                case 3, 4 -> text("memories", number(s.memories));
                case 5 -> text("badges", Integer.bitCount(s.badges));
                default -> text("prices");
            };
            line(g, 147, 30, 162, heading, ROSE);
            g.fill(x + 147, y + 41, x + 309, y + 42, RULE);

            if (tab == 1) {
                for (int i = 0; i < 6; i++) {
                    int rowY = y + 46 + i * 22;
                    double share = s.share(i);
                    g.fill(x + 168, rowY, x + 288, rowY + 18, PLATE_BORDER);
                    g.fill(x + 169, rowY + 1, x + 287, rowY + 17, CARD_BG);
                    int fill = (int) Math.round(118 * share);
                    if (fill > 0) {
                        int barColor = i == 3 && s.strike > 0 ? 0xffd7c7c2 : 0xffecc0cf;
                        g.fill(x + 169, rowY + 1, x + 169 + fill, rowY + 17, barColor);
                    }
                    var name = text("job" + i);
                    String stat = s.jobs[i] + " · " + Math.round(100 * share) + "%";
                    g.drawString(font, name, x + 173, rowY + 5, INK, false);
                    g.drawString(font, stat, x + 284 - font.width(stat), rowY + 5, ROSE, false);
                    if (mx >= x + 168 && mx < x + 288 && my >= rowY && my < rowY + 18) {
                        hoverTip = text("job" + i).copy().append("  " + stat + "\n").append(text("jobTip" + i));
                    }
                }
                line(g, 147, 187, 112, text("jobHelp"), PigmeeUi.MUTED);
            } else if (tab == 2) {
                int descTop = s.tech < RESEARCH.length ? 69 : 50;
                g.drawWordWrap(font, text(s.tech == RESEARCH.length ? "complete" : "studyTip" + s.tech),
                        x + 147, y + descTop, 162, INK);
                g.fill(x + 147, y + 124, x + 309, y + 136, PLATE_BORDER);
                g.fill(x + 148, y + 125, x + 308, y + 135, CARD_BG);
                for (int i = 0; i < 16; i++) {
                    int color = i < s.colors ? DyeColor.byId(i).getTextureDiffuseColor() | 0xff000000 : 0xffe6d6d0;
                    g.fill(x + 149 + 10 * i, y + 126, x + 158 + 10 * i, y + 134, color);
                }
                line(g, 147, 174, 162, text("progress", s.tech), INK);
                progressBar(g, 147, 188, 162, 8, s.tech / (double) RESEARCH.length);
            } else if (tab == 3 && confirming) {
                g.fill(x + 147, y + 48, x + 309, y + 148, PLATE_BORDER);
                g.fill(x + 148, y + 49, x + 308, y + 147, CARD_BG);
                g.drawWordWrap(font, text("reset"), x + 154, y + 56, 150, INK);
            } else if (tab == 4) {
                String income = s.memoryRate() < 1e5
                        ? Double.toString(Math.round(100 * s.memoryRate()) / 100.0)
                        : number(s.memoryRate());
                line(g, 147, 92, 162, text("income", income), INK);
                if (s.laws < LAWS.length) {
                    g.drawWordWrap(font, text("lawTip" + s.laws), x + 147, y + 132, 162, INK);
                } else {
                    g.fill(x + 147, y + 108, x + 309, y + 160, PLATE_BORDER);
                    g.fill(x + 148, y + 109, x + 308, y + 159, CARD_BG);
                    g.drawWordWrap(font, text(s.sent ? "lawTipDone" : "lawTip4"), x + 154, y + 116, 150, INK);
                }
                int tiles = Math.min(ALL, (int) s.tiles);
                line(g, 147, 174, 118, text("map", tiles), ROSE);
                String pct = Math.round(100.0 * tiles / ALL) + "%";
                g.drawString(font, pct, x + 309 - font.width(pct), y + 174, PigmeeUi.MUTED, false);
                progressBar(g, 147, 188, 162, 8, s.tiles / ALL);
            } else if (tab == 5) {
                for (int i = 0; i < 10; i++) {
                    int rowY = y + 45 + i * 12;
                    boolean unlocked = s.badge(i);
                    boolean hovered = mx >= x + 147 && mx < x + 309 && my >= rowY && my < rowY + 12;
                    if (hovered) g.fill(x + 147, rowY, x + 309, rowY + 12, CARD_BG);
                    g.fill(x + 150, rowY + 3, x + 155, rowY + 8, unlocked ? ROSE : 0xffccb7b9);
                    line(g, 159, 47 + i * 12, 148,
                            unlocked ? text("badge" + i) : Component.literal("???"),
                            unlocked ? INK : 0xffa58d91);
                    if (hovered && unlocked) {
                        hoverTip = text("badge" + i).copy().append("\n").append(text("badgeDesc" + i));
                    }
                }
                if (!(s.sent && s.endless)) {
                    int tiles = Math.min(ALL, (int) s.tiles);
                    line(g, 147, 174, 118, text("map", tiles), ROSE);
                    String pct = Math.round(100.0 * tiles / ALL) + "%";
                    g.drawString(font, pct, x + 309 - font.width(pct), y + 174, PigmeeUi.MUTED, false);
                    progressBar(g, 147, 188, 162, 8, s.tiles / ALL);
                }
            }
        }

        super.render(g, mx, my, partialTick);
        if (hoverTip != null) g.renderTooltip(font, font.split(hoverTip, 180), mx, my);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float tick) {}
}
