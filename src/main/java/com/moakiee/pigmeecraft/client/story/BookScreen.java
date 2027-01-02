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
import net.minecraft.client.gui.GuiGraphicsExtractor;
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
    private static final int W = 320, H = 234, LINE = 11, PARA_GAP = 6;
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
                mc.gui.setScreen(new BookScreen(tag));
            }
            case UPDATE -> {
                if (mc.gui.screen() instanceof BookScreen screen) {
                    screen.update(tag, false);
                    if (!screen.currentLayoutKey().equals(screen.layoutKey)) screen.rebuildWidgets();
                    else screen.refreshWidgets();
                }
            }
            case FINDER, FIREWORK -> {
                var at = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(4));
                mc.level.createFireworks(at.x, at.y, at.z, 0, 0, 0,
                        List.of(PigmeeFireworks.displayStar().get(DataComponents.FIREWORK_EXPLOSION)), false);
                if (packet.view() == StoryPackets.View.FINDER) mc.gui.setScreen(new FinderScreen(tag));
            }
            case RESULT -> {
                if (mc.gui.screen() instanceof FinderScreen screen) screen.result(tag);
            }
        }
    }

    private void update(CompoundTag tag, boolean opening) {
        s = Story.load(tag);
        gifted = tag.getBooleanOr("Gift", false);
        if (s.waiting()) reviewingEnding = false;
        var mc = Minecraft.getInstance();
        int offline = tag.getIntOr("Offline", 0);
        String notice = tag.getStringOr("Notice", "");
        if (opening && offline > 0) {
            noticeText = text("offline", formatDuration(offline));
            noticeTicks = 140;
        } else if (!notice.isEmpty()) {
            noticeText = text(notice);
            noticeTicks = 120;
            if (notice.equals("finish")) {
                var at = mc.player.getEyePosition().add(mc.player.getLookAngle().scale(7));
                mc.level.createFireworks(at.x, at.y, at.z, 0, 0, 0,
                        List.of(PigmeeFireworks.displayStar().get(DataComponents.FIREWORK_EXPLOSION)), false);
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0F, 0.7F));
            } else if (notice.equals("friend") || notice.equals("math")) {
                mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.EXPERIENCE_ORB_PICKUP, 1.15F, 0.5F));
            }
        } else if (tag.contains("NewBadge")) {
            int badge = tag.getIntOr("NewBadge", 0);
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
        net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Move(action, index, batch));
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
            endingBtn = button(147, 180, 162, Component.empty(), () -> {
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
            pickBtn = button(147, 180, 98, text("pick"), () -> move(PICK, 0));
            batchBtn = button(249, 180, 60, Component.empty(), () -> {
                batch = (batch + 1) % BATCH.length;
                refreshWidgets();
            });
        } else if (tab == 1) {
            for (int i = 0; i < 6; i++) {
                int n = i;
                jobMinus[i] = button(147, 46 + i * 22, 18, Component.literal("−"),
                        () -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Move(JOB, n, -1)));
                jobPlus[i] = button(291, 46 + i * 22, 18, Component.literal("+"),
                        () -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Move(JOB, n, 1)));
            }
            balanceBtn = button(263, 180, 46, text("balance"),
                    () -> net.neoforged.neoforge.client.network.ClientPacketDistributor.sendToServer(new StoryPackets.Move(JOB, 0, 0)));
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
                turnBtn = button(147, 180, 162, Component.empty(), () -> {
                    confirming = true;
                    rebuildWidgets();
                });
            } else {
                confirmTurnBtn = button(147, 156, 162, Component.empty(), () -> {
                    confirming = false;
                    tab = 0;
                    move(TURN, 0);
                });
                cancelTurnBtn = button(147, 180, 162, text("cancel"), () -> {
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
            reviewBtn = button(147, 180, 162, text("reviewEnding"), () -> {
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
                endingBtn.setSecondary(null);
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
                if (unlocked) {
                    var left = text("facility" + i).copy().append(" " + s.bought[i]);
                    var price = s.price(i, count);
                    var right = s.bought[i] >= 10000
                            ? Component.literal("MAX")
                            : Component.literal("+" + Math.max(1, count) + " / " + price);
                    b.setMessage(left);
                    b.setSecondary(right);
                    b.active = count > 0;
                    int mult = s.facilityMultiplier(i);
                    int next = s.nextMilestone(i);
                    var tip = left.copy().append("  ").append(right)
                            .append("\n").append(text("effect" + i))
                            .append("\n").append(next > 0 ? text("milestone", mult, next) : text("milestoneMax", mult));
                    b.setTooltip(Tooltip.create(tip));
                } else {
                    b.setMessage(text("lock1"));
                    b.setSecondary(null);
                    b.active = false;
                    b.setTooltip(Tooltip.create(text("lock1").copy().append("\n").append(text("effect" + i))));
                }
            }
            if (batchBtn != null) {
                batchBtn.setMessage(Component.literal(batch < 3 ? "×" + BATCH[batch] : "MAX"));
                batchBtn.setTooltip(Tooltip.create(text("batchTip")));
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
                var left = text("research" + s.tech);
                var right = text("costWisdom", price);
                studyBtn.setMessage(left);
                studyBtn.setSecondary(right);
                studyBtn.active = s.wisdom >= price;
                studyBtn.setHighlighted(studyBtn.active);
                studyBtn.setTooltip(Tooltip.create(left.copy().append(" · ").append(right)
                        .append("\n").append(text("studyTip" + s.tech))));
            }
            if (colorsBtn != null) {
                if (s.tech < 5) {
                    colorsBtn.setMessage(text("colorsLocked"));
                    colorsBtn.setSecondary(null);
                    colorsBtn.active = false;
                    colorsBtn.setTooltip(Tooltip.create(text("colorsLocked").copy().append("\n").append(text("colorTip"))));
                } else {
                    var left = text("colorsLabel", s.colors);
                    var right = s.colors == 16 ? Component.literal("MAX") : text("costWisdom", s.colorPrice());
                    colorsBtn.setMessage(left);
                    colorsBtn.setSecondary(right);
                    colorsBtn.active = s.colors < 16 && s.wisdom >= s.colorPrice();
                    colorsBtn.setTooltip(Tooltip.create(left.copy().append(" · ").append(right)
                            .append("\n").append(text("colorTip"))));
                }
            }
            if (autoBtn != null) {
                autoBtn.setMessage(text(s.pausedAuto ? "resume" : "pause"));
                autoBtn.setSecondary(null);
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
                    var left = text("perk" + i).copy().append(" " + s.perks[i] + "/5");
                    var right = s.perks[i] == 5 ? Component.literal("MAX") : text("costMemory", number(s.perkPrice(i)));
                    b.setMessage(left);
                    b.setSecondary(right);
                    b.active = s.perks[i] < 5 && s.memories >= s.perkPrice(i);
                    b.setTooltip(Tooltip.create(left.copy().append(" · ").append(right)
                            .append("\n").append(text("perkTip" + i))));
                }
                if (turnBtn != null) {
                    if (s.canTurn()) {
                        turnBtn.setMessage(text("turnLabel"));
                        turnBtn.setSecondary(text("gainMemory", number(s.memoryGain())));
                    } else {
                        turnBtn.setMessage(text("turnLock"));
                        turnBtn.setSecondary(null);
                    }
                    turnBtn.active = s.canTurn();
                    turnBtn.setHighlighted(s.canTurn());
                    turnBtn.setTooltip(Tooltip.create(text("reset")));
                }
            } else if (confirmTurnBtn != null) {
                confirmTurnBtn.setMessage(text("turnLabel"));
                confirmTurnBtn.setSecondary(text("gainMemory", number(s.memoryGain())));
                confirmTurnBtn.active = s.canTurn();
                confirmTurnBtn.setHighlighted(s.canTurn());
            }
        } else if (tab == 4) {
            if (worldBtn != null) {
                var left = text("worldLabel", number(s.worldCount()));
                var right = s.worlds >= 100 ? Component.literal("MAX") : text("costMemory", number(s.worldPrice()));
                worldBtn.setMessage(left);
                worldBtn.setSecondary(right);
                worldBtn.active = s.worlds < 100 && s.memories >= s.worldPrice();
                var tip = text("worldTip").copy().append("\n")
                        .append(text("worldDetail", s.worlds, number(s.replicas)));
                worldBtn.setTooltip(Tooltip.create(tip));
            }
            if (universeBtn != null) {
                var left = text("universeLabel", s.universes);
                var right = s.universes >= 100 ? Component.literal("MAX") : text("costMemory", number(s.universePrice()));
                universeBtn.setMessage(left);
                universeBtn.setSecondary(right);
                universeBtn.active = s.universes < 100 && s.memories >= s.universePrice();
                universeBtn.setTooltip(Tooltip.create(left.copy().append(" · ").append(right)
                        .append("\n").append(text("universeTip"))));
            }
            if (lawBtn != null && s.laws < LAWS.length) {
                var left = text("law" + s.laws);
                var right = text("costMemory", LAWS[s.laws]);
                lawBtn.setMessage(left);
                lawBtn.setSecondary(right);
                lawBtn.active = s.memories >= LAWS[s.laws];
                lawBtn.setHighlighted(lawBtn.active);
                lawBtn.setTooltip(Tooltip.create(left.copy().append(" · ").append(right)
                        .append("\n").append(text("lawTip" + s.laws))));
            }
        }
    }

    private void line(GuiGraphicsExtractor g, int left, int top, int max, Component label, int color) {
        String str = label.getString();
        if (font.width(str) > max) str = font.plainSubstrByWidth(str, Math.max(4, max - font.width("…"))) + "…";
        g.text(font, str, x + left, y + top, color, false);
    }

    private void pair(GuiGraphicsExtractor g, int left, int rightEdge, int top, Component label, String value, int labelColor, int valueColor) {
        int valW = font.width(value);
        int maxLeft = Math.max(8, rightEdge - left - valW - 4);
        String str = label.getString();
        if (font.width(str) > maxLeft) str = font.plainSubstrByWidth(str, Math.max(4, maxLeft - font.width("…"))) + "…";
        g.text(font, str, x + left, y + top, labelColor, false);
        g.text(font, value, x + rightEdge - valW, y + top, valueColor, false);
    }

    private void wrap(GuiGraphicsExtractor g, Component text, int left, int top, int maxWidth, int color) {
        int curY = y + top;
        for (var line : font.split(text, maxWidth)) {
            if (font.width(line) == 0) {
                curY += PARA_GAP;
                continue;
            }
            g.text(font, line, x + left, curY, color, false);
            curY += LINE;
        }
    }

    private void card(GuiGraphicsExtractor g, int left, int top, int right, int bottom) {
        g.fill(x + left, y + top, x + right, y + bottom, PLATE_BORDER);
        g.fill(x + left + 1, y + top + 1, x + right - 1, y + bottom - 1, CARD_BG);
    }

    private void progressBar(GuiGraphicsExtractor g, int left, int top, int width, int height, double ratio) {
        int x0 = x + left, y0 = y + top;
        g.fill(x0, y0, x0 + width, y0 + height, PLATE_BORDER);
        g.fill(x0 + 1, y0 + 1, x0 + width - 1, y0 + height - 1, BAR_BG);
        int fill = (int) Math.round((width - 2) * Math.clamp(ratio, 0, 1));
        if (fill > 0) g.fill(x0 + 1, y0 + 1, x0 + 1 + fill, y0 + height - 1, BAR_FILL);
    }

    private void landscape(GuiGraphicsExtractor g) {
        g.fill(x + 12, y + 28, x + 132, y + 90, PLATE_BORDER);
        int a = x + 13, b = y + 29;
        g.fillGradient(a, b, a + 118, b + 60, 0xff8fc8db, 0xffffe4bd);
        g.fill(a + 94, b + 7, a + 107, b + 20, 0xffffefb0);
        g.fill(a + 10, b + 12, a + 34, b + 16, 0xfffff5ed);
        g.fill(a + 16, b + 9, a + 28, b + 14, 0xfffff5ed);
        for (int i = 0; i < 29; i++) {
            int h = (int) (5 * Math.cos(i * .33));
            g.fill(a + i * 4, b + 37 + h, a + i * 4 + 4, b + 55, 0xff8db68c);
        }
        g.fill(a + 116, b + 37, a + 118, b + 55, 0xff8db68c);
        g.fill(a, b + 47, a + 118, b + 60, 0xffabc774);
        if (s.homes > 0) cottage(g, a + 4, b + 28, false);
        if (s.village()) g.item(new ItemStack(Items.OAK_SAPLING), a + 99, b + 32);
        if (s.science()) cottage(g, a + 81, b + 22, true);
        g.pose().pushMatrix();
        g.pose().translate(a + (s.population >= 2 ? 21 : 43), b + 20);
        g.pose().scale(2, 2);
        g.item(PigmeeFumos.PIGMEE_FUMO_ITEM.get().getDefaultInstance(), 0, 0);
        if (s.population >= 2) {
            g.item(PigmeeFumos.PIGMEE_FUMO_ITEM.get().getDefaultInstance(), 16, 0);
        }
        g.pose().popMatrix();
    }

    private static void cottage(GuiGraphicsExtractor g, int a, int b, boolean academy) {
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

    private void mosaic(GuiGraphicsExtractor g) {
        g.fill(x + 24, y + 27, x + 121, y + 124, PLATE_BORDER);
        int lit = Math.min(ALL, (int) s.tiles);
        for (int i = 0; i < 256; i++) {
            int u = i % 16, v = i / 16;
            int c = 0xff879eba;
            if (u >= 2 && u < 14 && v >= 2 && v < 14) c = 0xfff8b5b5;
            if (v >= 6 && v <= 7 && (u == 4 || u == 11)) c = INK;
            if (u >= 5 && u <= 10 && v >= 8 && v <= 11) c = 0xffed8b93;
            if (v >= 9 && v <= 10 && (u == 6 || u == 9)) c = ROSE;
            int a = x + 25 + u * 6, b = y + 28 + v * 6;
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

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float partialTick) {
        super.extractBackground(g, mx, my, partialTick);
        PigmeeUi.drawWindow(g, x, y, W, H);
        g.fill(x + 5, y + 23, x + W - 5, y + 206, FRAME);
        g.fill(x + 6, y + 24, x + W - 6, y + 205, PAPER);
        PigmeeUi.drawDivider(g, x + 139, y + 24, 181);

        line(g, 9, 6, 284, text("header", title, s.chapter(), text("chapter" + s.chapter()), s.pages + 1), 0xffffffff);

        boolean map = showingEnding() || tab == 4 || tab == 5;
        if (map) mosaic(g);
        else landscape(g);

        int start = map ? 128 : 96;
        String rateValue = text("rate", s.waiting() ? "0" : formatRate(s.rate() + Math.log10(s.speed()))).getString();
        pair(g, 12, 132, start, text("statCarrots"), format(s.carrots), INK, INK);
        pair(g, 12, 132, start + LINE, text("statRate"), rateValue, PigmeeUi.MUTED, ROSE);
        pair(g, 12, 132, start + LINE * 2, text("statPop"), number(s.population), INK, INK);
        if (!map) {
            pair(g, 12, 132, start + LINE * 3, text("statHomes"), number(s.homes), INK, INK);
            if (s.science()) pair(g, 12, 132, start + LINE * 4, text("statWisdom"), format(s.wisdom), INK, INK);
        }

        g.fill(x + 12, y + 162, x + 132, y + 163, RULE);
        Component bottomNote = noticeTicks > 0 ? noticeText : s.waiting() ? text("map", 256) : goal();
        wrap(g, bottomNote, 12, 168, 120, ROSE);

        Component hoverTip = null;

        if (showingEnding()) {
            boolean orderPending = !s.sent && s.waiting();
            line(g, 147, 30, 162, text(orderPending ? "order" : "itWasYou"), ROSE);
            g.fill(x + 147, y + 41, x + 309, y + 42, RULE);
            wrap(g, text(orderPending ? "letter" : gifted ? "ending" : "alternate"), 147, 48, 162, INK);
            if (!orderPending) {
                card(g, 206, 124, 250, 168);
                g.pose().pushMatrix();
                g.pose().translate(x + 212, y + 130);
                g.pose().scale(2, 2);
                g.item(PigmeeFumos.WORLD_PIGMEE_ITEM.get().getDefaultInstance(), 0, 0);
                g.pose().popMatrix();
            }
            var footer = text("epilogueFooter");
            g.text(font, footer, x + (W - font.width(footer)) / 2, y + 215, PigmeeUi.MUTED, false);
        } else {
            switch (tab) {
                case 0 -> pair(g, 147, 309, 30, text("pricesLeft"), text("pricesRight").getString(), ROSE, PigmeeUi.MUTED);
                case 1 -> {
                    if (s.strike > 0) line(g, 147, 30, 162, text("strike"), ROSE);
                    else pair(g, 147, 309, 30, text("weightsLeft"), text("weightsRight").getString(), ROSE, PigmeeUi.MUTED);
                }
                case 2 -> pair(g, 147, 309, 30, text("statWisdom"), format(s.wisdom), ROSE, ROSE);
                case 3, 4 -> pair(g, 147, 309, 30, text("statMemories"), number(s.memories), ROSE, ROSE);
                case 5 -> pair(g, 147, 309, 30, text("badgesLabel"), Integer.bitCount(s.badges) + " / 10", ROSE, ROSE);
            }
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
                    g.text(font, name, x + 173, rowY + 5, INK, false);
                    g.text(font, stat, x + 284 - font.width(stat), rowY + 5, ROSE, false);
                    if (mx >= x + 168 && mx < x + 288 && my >= rowY && my < rowY + 18) {
                        hoverTip = text("job" + i).copy().append("  " + stat + "\n").append(text("jobTip" + i));
                    }
                }
                line(g, 147, 185, 112, text("jobHelp"), PigmeeUi.MUTED);
            } else if (tab == 2) {
                if (s.tech < RESEARCH.length) {
                    card(g, 147, 68, 309, 96);
                    wrap(g, text("studyTip" + s.tech), 153, 72, 150, INK);
                } else {
                    card(g, 147, 46, 309, 96);
                    wrap(g, text("complete"), 153, 55, 150, INK);
                }
                card(g, 147, 124, 309, 136);
                for (int i = 0; i < 16; i++) {
                    int color = i < s.colors ? DyeColor.byId(i).getTextureDiffuseColor() | 0xff000000 : 0xffe6d6d0;
                    g.fill(x + 149 + 10 * i, y + 126, x + 158 + 10 * i, y + 134, color);
                }
                pair(g, 147, 309, 174, text("progress", s.tech), Math.round(100.0 * s.tech / RESEARCH.length) + "%", INK, PigmeeUi.MUTED);
                progressBar(g, 147, 188, 162, 8, s.tech / (double) RESEARCH.length);
            } else if (tab == 3 && confirming) {
                card(g, 147, 46, 309, 148);
                wrap(g, text("reset"), 153, 54, 150, INK);
            } else if (tab == 4) {
                String income = s.memoryRate() < 1e5
                        ? Double.toString(Math.round(100 * s.memoryRate()) / 100.0)
                        : number(s.memoryRate());
                pair(g, 147, 309, 92, text("statMemRate"), text("rate", income).getString(), INK, ROSE);
                if (s.laws < LAWS.length) {
                    card(g, 147, 130, 309, 166);
                    wrap(g, text("lawTip" + s.laws), 153, 136, 150, INK);
                } else {
                    card(g, 147, 108, 309, 166);
                    wrap(g, text(s.sent ? "lawTipDone" : "lawTip4"), 153, 116, 150, INK);
                }
                int tiles = Math.min(ALL, (int) s.tiles);
                pair(g, 147, 309, 174, text("map", tiles), Math.round(100.0 * tiles / ALL) + "%", ROSE, PigmeeUi.MUTED);
                progressBar(g, 147, 188, 162, 8, s.tiles / ALL);
            } else if (tab == 5) {
                for (int i = 0; i < 10; i++) {
                    int rowY = y + 46 + i * 12;
                    boolean unlocked = s.badge(i);
                    boolean hovered = mx >= x + 147 && mx < x + 309 && my >= rowY && my < rowY + 12;
                    if (hovered) g.fill(x + 147, rowY, x + 309, rowY + 12, CARD_BG);
                    g.fill(x + 150, rowY + 3, x + 155, rowY + 8, unlocked ? ROSE : 0xffccb7b9);
                    line(g, 159, 48 + i * 12, 148,
                            unlocked ? text("badge" + i) : Component.literal("???"),
                            unlocked ? INK : 0xffa58d91);
                    if (hovered && unlocked) {
                        hoverTip = text("badge" + i).copy().append("\n").append(text("badgeDesc" + i));
                    }
                }
                if (!(s.sent && s.endless)) {
                    int tiles = Math.min(ALL, (int) s.tiles);
                    pair(g, 147, 309, 174, text("map", tiles), Math.round(100.0 * tiles / ALL) + "%", ROSE, PigmeeUi.MUTED);
                    progressBar(g, 147, 188, 162, 8, s.tiles / ALL);
                }
            }
        }

        super.extractRenderState(g, mx, my, partialTick);
        if (hoverTip != null) g.setTooltipForNextFrame(font, font.split(hoverTip, 180), mx, my);
    }

    @Override public void extractBackground(GuiGraphicsExtractor g, int mx, int my, float tick) {}
}
