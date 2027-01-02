package com.moakiee.pigmeecraft.story;

import java.util.Arrays;
import net.minecraft.nbt.CompoundTag;

/** One player's book. All clocks are production seconds. Only carrots and wisdom use log10 balances. */
public final class Story {
    public static final int[] BATCH = {1, 10, 100, 10000};
    public static final int[] RESEARCH = {2, 4, 7, 11, 17, 24, 34};
    public static final int[] LAWS = {240, 1200, 6400, 36000};
    public static final int[] PERKS = {1, 1, 2, 3, 5, 8};
    private static final double[] BASE = {10, 50, 200, 800, 3000, 20000};
    private static final double[] GROWTH = {1.35, 1.55, 1.6, 1.8, 2, 2.4};
    private static final double ZERO = -1e9;
    public static final int ALL = 256;
    public enum Action { PICK, BUY, JOB, STUDY, COLOR, TURN, PERK, WORLD, UNIVERSE, LAW, AUTO, SEND, CONTINUE }
    public final int[] bought = new int[6], jobs = {6, 1, 1, 1, 1, 1}, perks = new int[6];
    public double carrots = ZERO, wisdom = ZERO, population = 1, homes, memories, replicas, tiles;
    public int pages, tech, colors, worlds, universes, laws, badges, seconds, strike;
    public boolean picked, automation, pausedAuto, sent, endless;
    public long savedAt;

    public boolean waiting() { return tiles >= ALL && !endless; }
    public boolean village() { return population >= 12 || bought[5] > 0; }
    public boolean science() { return bought[5] >= 5; }
    public boolean canTurn() { return tech == RESEARCH.length && carrots >= 60 && !waiting(); }
    public int chapter() { return laws == 4 ? 5 : pages > 0 ? 4 : science() ? 3 : village() ? 2 : 1; }
    public boolean badge(int i) { return (badges & (1 << i)) != 0; }
    private void award(int i) { badges |= 1 << i; }

    public static String number(double n) {
        if (n < 1e5) return Long.toString((long) Math.floor(n + 1e-8));
        return format(Math.log10(n));
    }

    public static String format(double log) {
        if (log < 5) return Long.toString((long) Math.floor(Math.pow(10, log) + 1e-8));
        int exp = (int) log;
        double mantissa = Math.round(Math.pow(10, log - exp) * 100) / 100.0;
        return mantissa >= 10 ? "1e" + (exp + 1) : mantissa + "e" + exp;
    }

    public static String formatRate(double log) {
        if (log < 2) {
            double v = Math.round(Math.pow(10, log) * 10) / 10.0;
            return Math.abs(v - Math.rint(v)) < 1e-6 ? Long.toString(Math.round(v)) : Double.toString(v);
        }
        return format(log);
    }

    private static double add(double a, double b) {
        if (a == ZERO || b == ZERO) return Math.max(a, b);
        return Math.max(a, b) + Math.log10(1 + Math.pow(10, -Math.abs(a - b)));
    }

    private static double spend(double balance, double price) {
        return balance <= price + 1e-12 ? ZERO : balance + Math.log10(1 - Math.pow(10, price - balance));
    }

    public int facilityMultiplier(int i) {
        int n = bought[i];
        return n >= 100 ? 16 : n >= 50 ? 8 : n >= 25 ? 4 : n >= 10 ? 2 : 1;
    }

    public int nextMilestone(int i) {
        int n = bought[i];
        return n < 10 ? 10 : n < 25 ? 25 : n < 50 ? 50 : n < 100 ? 100 : 0;
    }

    private double facility(int i) {
        return bought[i] * (double) facilityMultiplier(i);
    }

    public double cost(int i, int amount) {
        if (amount == 0) return ZERO;
        double ratio = GROWTH[i];
        return Math.log10(BASE[i] / (ratio - 1)) + (bought[i] + amount) * Math.log10(ratio)
                + Math.log10(1 - Math.pow(ratio, -amount));
    }

    public String price(int i, int count) {
        if (bought[i] >= 10000) return "MAX";
        double log = cost(i, Math.max(1, count));
        return log < 5 ? Long.toString((long) Math.ceil(Math.pow(10, log) - 1e-8)) : format(log);
    }

    public int affordable(int i, int batch) {
        int lo = 0, hi = Math.min(batch, 10000 - bought[i]);
        while (lo < hi) {
            int mid = (lo + hi + 1) / 2;
            if (cost(i, mid) <= carrots + 1e-12) lo = mid;
            else hi = mid - 1;
        }
        return lo;
    }

    private void buy(int i, int batch) {
        if (i == 5 && !village()) return;
        int n = affordable(i, batch);
        if (n == 0) return;
        carrots = spend(carrots, cost(i, n));
        bought[i] += n;
        if (i == 0) population += n;
        if (i == 2) homes += n;
        if (population >= 2) award(0);
    }

    public double share(int job) {
        if (!village()) return job == 0 ? 1 : 0;
        int total = 0;
        for (int weight : jobs) total += weight;
        return total == 0 ? (job == 0 ? 1 : 0) : (double) jobs[job] / total;
    }

    /** Land, honey and happiness boost different parts of the economy. One founder always farms. */
    public double rate() {
        double farmers = Math.max(1, population * share(0));
        double power = strike > 0 ? 1 : 1 + share(3) * (tech >= 3 ? 80 : 6);
        double log = Math.log10(farmers * power * (1 + 12 * share(5)))
                + Math.log10(1 + facility(1) * .33 * (1 + 10 * share(4)))
                + Math.log10(1 + facility(3) * .4)
                + Math.log10(1 + facility(4) * .5 * (1 + 12 * share(2)))
                + Math.log10(1 + facility(0) * .1);
        if (tech >= 2) log += Math.max(0, carrots) * .05;
        if (tech >= 3) log += 2;
        if (tech >= 4) log += 3;
        if (tech >= 7) log += 3.4;
        if (tech >= 6) log += Math.min(150, Math.max(0, wisdom)) * Math.log10(2);
        log += colors * .7 + Math.min(120, pages) * (1.5 + perks[4] * .5);
        if (laws >= 1) log *= 1.05;
        if (laws >= 4) log += 12 * Math.pow(Math.log10(1 + worldCount()), 2);
        if (pages > 0) log += 8 * Math.log10(1 + worldCount()) + 4 * universes;
        return Math.min(100000, log * (1 + .03 * perks[5]));
    }

    public double memoryGain() { return Math.max(1, Math.floor(Math.max(0, carrots) / 30)); }
    public double perkPrice(int i) { return PERKS[i] * (1 << perks[i]); }
    public double worldCount() { return worlds + replicas; }
    public double worldPrice() { return Math.ceil(2 * Math.pow(laws >= 2 ? 1.38 : 1.6, worlds)); }
    public double universePrice() { return Math.ceil(30 * Math.pow(2.3, universes)); }
    public double memoryRate() {
        return Math.sqrt(worldCount()) * (1 + universes) * (laws >= 3 ? 1 + Math.log10(1 + memories) : 1) / 12;
    }

    public double speed() {
        return 1 + Math.log10(1 + worldCount()) + (laws >= 3 ? Math.log10(1 + memories) : 0);
    }

    public int catchUp(long now) {
        int credited = 0;
        if (savedAt > 0 && now > savedAt) {
            credited = (int) (Math.min(28_800_000L, now - savedAt) / 2000);
            advance(credited);
        }
        savedAt = now;
        return credited;
    }

    public double tileRate() {
        return laws < 4 ? 0 : (1 + Math.log10(1 + worldCount())) * (1 + Math.min(2000, Math.max(0, carrots)) / 500) / 390;
    }

    public void act(Action action, int i, int value) {
        if (waiting()) {
            if (action == Action.CONTINUE && sent) endless = true;
            return;
        }
        if (i < 0 || i >= 6) return;
        switch (action) {
            case PICK -> {
                carrots = add(carrots, 0);
                picked = true;
            }
            case BUY -> { if (value >= 0 && value < BATCH.length) buy(i, BATCH[value]); }
            case JOB -> {
                if (!village()) return;
                if (value == 0) Arrays.fill(jobs, 2);
                else if (Math.abs(value) == 1) jobs[i] = Math.clamp(jobs[i] + value, 0, 20);
            }
            case STUDY -> study();
            case COLOR -> {
                if (tech >= 5 && colors < 16 && wisdom >= colorPrice()) {
                    wisdom = spend(wisdom, colorPrice());
                    colors++;
                }
            }
            case TURN -> {
                if (canTurn()) turn();
            }
            case PERK -> {
                if (perks[i] < 5 && memories >= perkPrice(i)) {
                    memories -= perkPrice(i);
                    perks[i]++;
                }
            }
            case WORLD -> {
                if (worlds < 100 && memories >= worldPrice()) {
                    memories -= worldPrice();
                    worlds++;
                }
            }
            case UNIVERSE -> {
                if (universes < 100 && memories >= universePrice()) {
                    memories -= universePrice();
                    universes++;
                }
            }
            case LAW -> {
                if (laws < LAWS.length && memories >= LAWS[laws]) {
                    memories -= LAWS[laws++];
                }
            }
            case AUTO -> { if (automation) pausedAuto = !pausedAuto; }
            case SEND, CONTINUE -> {} // The server delivers the order atomically with the physical items.
        }
    }

    public int colorPrice() { return 17 + 2 * colors; }

    private void study() {
        if (science() && tech < RESEARCH.length && wisdom >= RESEARCH[tech]) {
            wisdom = spend(wisdom, RESEARCH[tech++]);
            automation = true;
        }
    }

    private void turn() {
        award(6);
        if (seconds <= 60) award(7);
        if (!picked) award(8);
        memories += memoryGain();
        pages++;
        Arrays.fill(bought, 0);
        carrots = perks[0] == 0 ? ZERO : perks[0] * 2;
        population = 1 + 12 * perks[1];
        homes = seconds = strike = 0;
        wisdom = ZERO;
        tech = perks[3];
        picked = false;
    }

    public void finish() {
        if (waiting() && !sent) {
            sent = true;
            award(9);
        }
    }

    /** Identical one-second steps for online and catch-up production, including auto-buy breakpoints. */
    public void advance(int elapsed) {
        for (int t = 0; t < elapsed && !waiting(); t++) {
            seconds++;
            if (share(3) == 1) {
                award(2);
                if (seconds % 30 == 0) {
                    strike = 10;
                    award(3);
                }
            }
            double speed = speed();
            double building = (1 + 12 * share(1)) * speed;
            homes = Math.min(1e180, homes + facility(5) * building / 45);
            double newcomers = homes * building * (1 + facility(2) * .01) / 60;
            if (newcomers > population) award(5);
            population = Math.min(1e200, population + newcomers);
            if (population >= 2) award(0);
            if (population >= 1e8) award(1);
            carrots = add(carrots, rate() + Math.log10(speed));
            if (science()) {
                double insight = Math.max(0, carrots) * .55 - 2 + Math.log10(speed);
                if (tech >= 4) insight += 4 + Math.log10(population);
                wisdom = add(wisdom, insight);
                if (wisdom >= 100) award(4);
            }
            if (automation && !pausedAuto && seconds % (6 - perks[2]) == 0) {
                // Preserve a reserve and prioritize higher-tier facilities.
                for (int i = 5; i >= 0; i--) {
                    if (bought[i] < 10000 && cost(i, 1) + 1 <= carrots) buy(i, 1 + perks[2] * 2);
                }
                if (perks[3] > 0) study();
            }
            replicas = Math.min(1e150, replicas + universes / 60.0 + (laws >= 4 ? worldCount() / 600 : 0));
            memories = Math.min(1e200, memories + memoryRate());
            tiles = Math.min(ALL, tiles + tileRate());
            if (strike > 0) strike--;
        }
    }

    public CompoundTag save() {
        var data = new CompoundTag();
        data.putIntArray("Bought", bought);
        data.putIntArray("Jobs", jobs);
        data.putIntArray("Perks", perks);
        data.putDouble("Carrots", carrots);
        data.putDouble("Wisdom", wisdom);
        data.putDouble("Population", population);
        data.putDouble("Homes", homes);
        data.putDouble("Memories", memories);
        data.putDouble("Replicas", replicas);
        data.putDouble("Tiles", tiles);
        data.putInt("Pages", pages);
        data.putInt("Tech", tech);
        data.putInt("Colors", colors);
        data.putInt("Worlds", worlds);
        data.putInt("Universes", universes);
        data.putInt("Laws", laws);
        data.putInt("Badges", badges);
        data.putInt("Seconds", seconds);
        data.putInt("Strike", strike);
        data.putBoolean("Picked", picked);
        data.putBoolean("Automation", automation);
        data.putBoolean("PausedAuto", pausedAuto);
        data.putBoolean("Sent", sent);
        data.putBoolean("Endless", endless);
        data.putLong("SavedAt", savedAt);
        return data;
    }

    private static void restore(int[] source, int[] dest, int max) {
        if (source.length != dest.length) return;
        for (int i = 0; i < dest.length; i++) dest[i] = Math.clamp(source[i], 0, max);
    }

    public static Story load(CompoundTag data) {
        Story s = new Story();
        if (!data.contains("Population")) return s;
        restore(data.getIntArray("Bought").orElseGet(() -> new int[0]), s.bought, 10000);
        restore(data.getIntArray("Jobs").orElseGet(() -> new int[0]), s.jobs, 20);
        restore(data.getIntArray("Perks").orElseGet(() -> new int[0]), s.perks, 5);
        s.carrots = Math.max(ZERO, data.getDoubleOr("Carrots", 0D));
        s.wisdom = Math.max(ZERO, data.getDoubleOr("Wisdom", 0D));
        s.population = Math.max(1, data.getDoubleOr("Population", 0D));
        s.homes = Math.max(0, data.getDoubleOr("Homes", 0D));
        s.memories = Math.max(0, data.getDoubleOr("Memories", 0D));
        s.replicas = Math.max(0, data.getDoubleOr("Replicas", 0D));
        s.tiles = Math.clamp(data.getDoubleOr("Tiles", 0D), 0, ALL);
        s.pages = Math.max(0, data.getIntOr("Pages", 0));
        s.tech = Math.clamp(data.getIntOr("Tech", 0), 0, RESEARCH.length);
        s.colors = Math.clamp(data.getIntOr("Colors", 0), 0, 16);
        s.worlds = Math.clamp(data.getIntOr("Worlds", 0), 0, 100);
        s.universes = Math.clamp(data.getIntOr("Universes", 0), 0, 100);
        s.laws = Math.clamp(data.getIntOr("Laws", 0), 0, LAWS.length);
        s.badges = data.getIntOr("Badges", 0);
        s.seconds = Math.max(0, data.getIntOr("Seconds", 0));
        s.strike = Math.clamp(data.getIntOr("Strike", 0), 0, 10);
        s.picked = data.getBooleanOr("Picked", false);
        s.automation = data.getBooleanOr("Automation", false);
        s.pausedAuto = data.getBooleanOr("PausedAuto", false);
        s.sent = data.getBooleanOr("Sent", false);
        s.endless = data.getBooleanOr("Endless", false);
        s.savedAt = data.getLongOr("SavedAt", 0L);
        return s;
    }
}
