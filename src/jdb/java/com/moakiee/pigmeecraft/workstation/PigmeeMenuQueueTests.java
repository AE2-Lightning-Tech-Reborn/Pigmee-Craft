package com.moakiee.pigmeecraft.workstation;

import java.util.List;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Deterministic transport faults exercise the same queue used by the native control screen. */
@GameTestHolder("pigmeecraft_pigmee_menu_interactions")
@PrefixGameTestTemplate(false)
public final class PigmeeMenuQueueTests {
    @GameTest(template = "empty")
    public static void trackedClicksReserveBatchAndNeverReplayUnknownInput(GameTestHelper h) {
        var q = new PigmeeMenuQueue(); var s = initial(); q.update(s);
        var tracked = q.track(List.of(new PigmeeMenuQueue.Click(0, 0, ClickType.PICKUP), new PigmeeMenuQueue.Click(1, 0, ClickType.PICKUP)));
        h.assertTrue(tracked.size() == 2 && q.tick(1) != null, "batch reserves both native clicks");
        q.update(reply(s, 1, PigmeeMenuStatePacket.STALE, s.slots(), s.carried()));
        h.assertTrue(tracked.get(0).join().equals("STALE_STATE") && tracked.get(1).join().equals("CANCELED") && q.tick(2) == null, "stale external click ends batch without replay");
        var unknown = q.track(List.of(new PigmeeMenuQueue.Click(0, 0, ClickType.PICKUP))); q.tick(2);
        for (int i = 0; i < 61; i++) q.tick(3);
        h.assertTrue(unknown.getFirst().join().equals("RESPONSE_UNKNOWN") && q.tick(3) == null, "unknown native acknowledgement never replays");
        for (int i = 0; i < 31; i++) q.offer(0, 0, ClickType.PICKUP);
        h.assertTrue(q.track(List.of(new PigmeeMenuQueue.Click(0, 0, ClickType.PICKUP), new PigmeeMenuQueue.Click(1, 0, ClickType.PICKUP))).isEmpty(), "no partial batch when capacity is insufficient");
        q.clear(); h.succeed();
    }
    @GameTest(template = "empty")
    public static void queueIncludesPendingInCapacityAndWaitsForMatchingReply(GameTestHelper h) {
        var q = new PigmeeMenuQueue(); var s = initial(); q.update(s);
        for (int i = 0; i < 32; i++) q.offer(i % 2, 0, ClickType.PICKUP);
        q.offer(99, 0, ClickType.PICKUP);
        h.assertTrue("queue_full".equals(q.notice()), "33rd click reports capacity");
        for (int i = 0; i < 32; i++) {
            var request = q.tick(i + 1);
            h.assertTrue(request != null && request.slot() == i % 2 && request.sequence() == i + 1 && request.revision() == s.revision(), "FIFO dispatch uses latest acknowledged revision");
            if (i == 0) { q.offer(98, 0, ClickType.PICKUP); h.assertTrue("queue_full".equals(q.notice()), "in-flight click occupies one of 32 entries"); }
            for (int wait = 0; wait < 3; wait++) h.assertTrue(q.tick(i + 2) == null, "no second dispatch before acknowledgement");
            q.update(reply(s, i + 100, PigmeeMenuStatePacket.ACCEPTED, s.slots(), s.carried()));
            h.assertTrue(q.tick(i + 2) == null, "unrelated sequence cannot release pending click");
            s = reply(s, i + 1, PigmeeMenuStatePacket.ACCEPTED, s.slots(), new ItemStack(Items.DIAMOND, i + 1)); q.update(s);
        }
        h.assertTrue(q.tick(33) == null, "overflow sentinel was never sent"); h.succeed();
    }

    @GameTest(template = "empty")
    public static void retryableRepliesDelayAndStopAfterEightRetries(GameTestHelper h) {
        for (int status : new int[] {PigmeeMenuStatePacket.BUSY, PigmeeMenuStatePacket.STALE}) {
            var q = new PigmeeMenuQueue(); var s = initial(); q.update(s); q.offer(0, 0, ClickType.PICKUP); q.offer(1, 0, ClickType.PICKUP);
            for (int attempt = 1; attempt <= 9; attempt++) {
                var request = q.tick(attempt);
                h.assertTrue(request != null && request.slot() == 0 && request.sequence() == attempt, "retry has fresh sequence and preserves first intent");
                s = reply(s, attempt, status, s.slots(), s.carried()); q.update(s);
                h.assertTrue(q.tick(attempt + 1) == null && q.tick(attempt + 1) == null, "two client ticks separate retries");
            }
            h.assertTrue("rejected".equals(q.notice()) && q.tick(10) == null, "ninth explicit denial ends the chain including dependent placement");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void timeoutAndPermanentRejectionNeverReplayUnknownResults(GameTestHelper h) {
        var q = new PigmeeMenuQueue(); var s = initial(); q.update(s); q.offer(0, 0, ClickType.PICKUP); q.offer(1, 0, ClickType.PICKUP);
        h.assertTrue(q.tick(1) != null, "initial click dispatched");
        q.update(reply(s, 1, PigmeeMenuStatePacket.NONE, s.slots(), s.carried()));
        for (int i = 0; i < 60; i++) h.assertTrue(q.tick(2) == null, "missing confirmation never sends another click");
        h.assertTrue(q.tick(2) == null && "timeout".equals(q.notice()), "confirmation deadline cancels entire unknown chain");
        var reconciled = reply(s, 1, PigmeeMenuStatePacket.ACCEPTED, s.slots(), new ItemStack(Items.DIAMOND, 7)); q.update(reconciled);
        for (int i = 0; i < 100; i++) h.assertTrue(q.tick(2) == null, "late acceptance does not revive old dependent placement");
        q.offer(1, 0, ClickType.PICKUP); h.assertTrue(q.tick(2) != null, "explicit new selection is possible after reconciling items");
        q.update(reply(reconciled, 2, PigmeeMenuStatePacket.REJECTED, reconciled.slots(), reconciled.carried()));
        h.assertTrue(q.tick(3) == null && "rejected".equals(q.notice()), "permanent rejection does not retry"); h.succeed();
    }

    @GameTest(template = "empty")
    public static void changedTargetCursorOrComponentsCancelRetry(GameTestHelper h) {
        for (int fault = 0; fault < 4; fault++) {
            var q = new PigmeeMenuQueue(); var s = initial(); q.update(s); q.offer(0, 0, ClickType.PICKUP); q.offer(1, 0, ClickType.PICKUP);
            h.assertTrue(q.tick(1) != null, "initial click dispatched");
            var target = s.slots().getFirst().stack().copy(); var carried = s.carried().copy();
            if (fault == 0) target.setCount(8);
            if (fault == 1) carried = new ItemStack(Items.DIAMOND);
            if (fault == 2) target.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, Component.literal("Changed"));
            if (fault == 3) { s.slots().getFirst().stack().setCount(8); target = s.slots().getFirst().stack(); }
            q.update(reply(s, 1, PigmeeMenuStatePacket.STALE, List.of(new PigmeeMenuStatePacket.SlotView(target, 0), s.slots().get(1)), carried));
            h.assertTrue("changed".equals(q.notice()), "count, cursor, components and snapshot alias mutations invalidate expectation");
            for (int wait = 0; wait < 4; wait++) h.assertTrue(q.tick(2) == null, "changed items never trigger blind retry or dependent click");
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void unrelatedSlotChangeAllowsRetryButLaterTargetChangeCancels(GameTestHelper h) {
        var q = new PigmeeMenuQueue(); var s = initial(); q.update(s); q.offer(0, 0, ClickType.PICKUP);
        h.assertTrue(q.tick(1) != null, "initial click dispatched");
        var unrelated = List.of(s.slots().getFirst(), new PigmeeMenuStatePacket.SlotView(new ItemStack(Items.STICK, 19), 1));
        s = reply(s, 1, PigmeeMenuStatePacket.STALE, unrelated, s.carried()); q.update(s);
        h.assertTrue(q.tick(2) == null && q.tick(2) == null, "retry delay");
        var retried = q.tick(2); h.assertTrue(retried != null && retried.revision() == s.revision(), "unrelated slot updates retain intended transfer");
        s = reply(s, 2, PigmeeMenuStatePacket.BUSY, unrelated, s.carried()); q.update(s);
        q.update(reply(s, 2, PigmeeMenuStatePacket.BUSY, List.of(new PigmeeMenuStatePacket.SlotView(new ItemStack(Items.EMERALD, 7), 0), unrelated.get(1)), s.carried()));
        for (int wait = 0; wait < 3; wait++) h.assertTrue(q.tick(3) == null, "target change during retry delay cancels before dispatch");
        h.assertTrue("changed".equals(q.notice()), "change is visible to user"); h.succeed();
    }

    @GameTest(template = "empty")
    public static void closingGenerationLeaseAndDisconnectDiscardPendingClicks(GameTestHelper h) {
        for (int fault = 0; fault < 4; fault++) {
            var q = new PigmeeMenuQueue(); var s = initial(); q.update(s); q.offer(0, 0, ClickType.PICKUP); q.offer(1, 0, ClickType.PICKUP);
            h.assertTrue(q.tick(1) != null, "initial click dispatched");
            if (fault == 0) {
                h.assertTrue(q.close() && !q.close(), "one close dispatch while waiting");
                q.update(reply(s, 1, PigmeeMenuStatePacket.ACCEPTED, s.slots(), new ItemStack(Items.DIAMOND, 7)));
            }
            if (fault == 1) q.update(new PigmeeMenuStatePacket(s.token(), UUID.randomUUID(), true, 1, -1, PigmeeMenuStatePacket.NONE, s.title(), s.slots(), s.carried()));
            if (fault == 2) q.update(new PigmeeMenuStatePacket(UUID.randomUUID(), s.menuToken(), true, 1, -1, PigmeeMenuStatePacket.NONE, s.title(), s.slots(), s.carried()));
            if (fault == 3) q.clear();
            for (int wait = 0; wait < 65; wait++) h.assertTrue(q.tick(2) == null, "lifecycle change never replays old chain");
            q.update(new PigmeeMenuStatePacket(s.token(), UUID.randomUUID(), false, 0, -1, PigmeeMenuStatePacket.NONE, Component.empty(), List.of(), ItemStack.EMPTY));
            q.offer(0, 0, ClickType.PICKUP); h.assertTrue(q.tick(2) == null, "closed menu ignores inputs");
            var fresh = initial(); q.update(fresh); q.offer(1, 0, ClickType.PICKUP);
            var next = q.tick(2); h.assertTrue(next != null && next.token().equals(fresh.token()) && next.menuToken().equals(fresh.menuToken()) && next.slot() == 1, "new session starts with only fresh intent");
        }
        h.succeed();
    }

    private static PigmeeMenuStatePacket initial() {
        return new PigmeeMenuStatePacket(UUID.randomUUID(), UUID.randomUUID(), true, 1, -1, PigmeeMenuStatePacket.NONE, Component.literal("Queue QA"),
                List.of(new PigmeeMenuStatePacket.SlotView(new ItemStack(Items.DIAMOND, 7), 0), new PigmeeMenuStatePacket.SlotView(ItemStack.EMPTY, 1)), ItemStack.EMPTY);
    }
    private static PigmeeMenuStatePacket reply(PigmeeMenuStatePacket s, int sequence, int status, List<PigmeeMenuStatePacket.SlotView> slots, ItemStack carried) {
        return new PigmeeMenuStatePacket(s.token(), s.menuToken(), true, s.revision() + 1, sequence, status, s.title(), slots, carried);
    }
}
