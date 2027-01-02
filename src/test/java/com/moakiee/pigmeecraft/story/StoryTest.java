package com.moakiee.pigmeecraft.story;

import static com.moakiee.pigmeecraft.story.Story.Action.*;
import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class StoryTest {
    @Test void routeToOrderWithoutClicksAndNoSecondReward() {
        Story s = new Story();
        int elapsed = 0;
        while (!s.waiting() && elapsed < 20000) {
            s.advance(10);
            elapsed += 10;
            if (!s.automation) for (int i = 5; i >= 0; i--) {
                if (s.bought[i] < (i == 5 ? 5 : i == 0 ? 18 : 8)) s.act(BUY, i, 0);
            }
            s.act(STUDY, 0, 0);
            s.act(COLOR, 0, 0);
            if (s.canTurn() && s.pages < 3) {
                System.out.println("Turn at " + elapsed);
                s.act(TURN, 0, 0);
            }
            if (s.worlds < 8) s.act(WORLD, 0, 0);
            if (s.universes < 3) s.act(UNIVERSE, 0, 0);
            s.act(LAW, 0, 0);
        }
        System.out.println("Completed at " + elapsed + ", balance " + Story.format(s.carrots));
        assertTrue(s.waiting());
        assertEquals(3, s.pages);
        assertTrue(s.badge(8));
        assertEquals(16, s.colors);
        int seconds = s.seconds;
        s.advance(20);
        s.act(CONTINUE, 0, 0);
        assertEquals(seconds, s.seconds);
        assertFalse(s.endless);
        s.finish();
        Story loaded = Story.load(s.save());
        assertTrue(loaded.sent && loaded.badge(9));
        loaded.act(CONTINUE, 0, 0);
        loaded.advance(3600);
        assertTrue(loaded.endless && !loaded.waiting());
        assertTrue(loaded.carrots > 1000 && Double.isFinite(loaded.carrots));
        assertTrue(loaded.sent);
    }

    @Test void preciseOpeningAndBatchLimits() {
        Story s = new Story();
        s.advance(9);
        s.act(BUY, 0, 0);
        assertEquals(1, s.population);
        s.act(PICK, 0, 0);
        s.act(BUY, 0, 0);
        assertEquals(2, s.population);
        assertEquals("0", Story.format(s.carrots));
        s.carrots = 2000;
        s.act(BUY, 5, 3);
        assertEquals(0, s.bought[5]);
        for (int b = 0; b < 3; b++) s.act(BUY, 1, b);
        assertEquals(111, s.bought[1]);
        s.act(BUY, -1, 0);
        s.act(BUY, 2, 127);
        assertEquals(0, s.bought[2]);
        s.act(BUY, 1, 3);
        assertTrue(s.bought[1] > 1000 && s.bought[1] <= 10000);
        assertTrue(Double.isFinite(s.carrots));
        assertFalse(s.canTurn());
    }

    @Test void catchUpMatchesRunningAndCapsAtEightHours() {
        Story s = new Story();
        s.savedAt = 1000;
        s.population = 200;
        s.bought[2] = 3;
        s.bought[5] = 10;
        s.homes = 3;
        s.automation = true;
        s.act(JOB, 1, 1);
        s.act(JOB, 1, 127);
        assertEquals(2, s.jobs[1]);
        s.advance(60);
        Story restored = Story.load(s.save());
        assertEquals(s.save(), restored.save());
        restored.catchUp(1_000 + 72_000_000L);
        s.savedAt = restored.savedAt;
        s.advance(14400);
        assertEquals(s.save(), restored.save());
        assertEquals(0, restored.catchUp(restored.savedAt));
        assertEquals(s.save(), restored.save());
    }

    @Test void rateFormattingMilestonesAndJobBalance() {
        Story s = new Story();
        assertEquals("1", Story.formatRate(s.rate()));
        s.bought[1] = 1;
        assertEquals("1.3", Story.formatRate(s.rate()));
        assertEquals(1, s.facilityMultiplier(1));
        assertEquals(10, s.nextMilestone(1));
        s.bought[1] = 25;
        assertEquals(4, s.facilityMultiplier(1));
        assertEquals(50, s.nextMilestone(1));
        s.bought[1] = 100;
        assertEquals(16, s.facilityMultiplier(1));
        assertEquals(0, s.nextMilestone(1));

        s.population = 20;
        s.act(JOB, 0, 0);
        for (int w : s.jobs) assertEquals(2, w);

        var tag = s.save();
        tag.putDouble("Population", -5);
        tag.putInt("Worlds", 999);
        tag.putDouble("Tiles", 500);
        Story clamped = Story.load(tag);
        assertEquals(1, clamped.population);
        assertEquals(100, clamped.worlds);
        assertEquals(Story.ALL, clamped.tiles);
    }

    @Test void turnPreservesAutomationAndPermanentProgress() {
        Story s = new Story();
        s.tech = 7;
        s.automation = true;
        s.colors = 8;
        s.carrots = 60;
        s.bought[5] = 5;
        s.memories = 5;
        s.act(PERK, 3, 0);
        s.act(TURN, 0, 0);
        assertEquals(4, s.memories);
        assertEquals(1, s.tech);
        assertEquals(1, s.pages);
        assertEquals(0, s.bought[5]);
        assertEquals(8, s.colors);
        assertTrue(s.automation && s.badge(7));
        s.act(TURN, 0, 0);
        assertEquals(1, s.pages);
        s.act(WORLD, 0, 0);
        s.advance(60);
        assertTrue(s.memories > 4);
    }
}
