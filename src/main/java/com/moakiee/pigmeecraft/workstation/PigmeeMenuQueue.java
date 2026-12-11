package com.moakiee.pigmeecraft.workstation;

import java.util.ArrayDeque;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

/** Client click sequencing against authoritative snapshots; unknown results are never replayed. */
public final class PigmeeMenuQueue {
    private static final int CAPACITY = 32, CONFIRM_TICKS = 60, MAX_RETRIES = 8;
    private final ArrayDeque<Intent> queue = new ArrayDeque<>();
    private PigmeeMenuStatePacket menu;
    private Intent pending;
    private int pendingSequence, pendingTicks, delay, noticeTicks;
    private boolean closing;
    private String notice;
    private static final class Intent {
        final int slot, button, type;
        int retries;
        ItemStack target, carried;
        java.util.concurrent.CompletableFuture<String> confirmation;
        Intent(int slot, int button, int type) { this.slot = slot; this.button = button; this.type = type; }
    }
    public void update(PigmeeMenuStatePacket snapshot) {
        if (!snapshot.visible()) { clear(); return; }
        if (menu == null || !menu.token().equals(snapshot.token()) || !menu.menuToken().equals(snapshot.menuToken())) {
            clear(); menu = snapshot; return;
        }
        menu = snapshot;
        if (closing || pending == null || pendingSequence != snapshot.replySequence() || snapshot.replyStatus() == PigmeeMenuStatePacket.NONE) return;
        if (snapshot.replyStatus() == PigmeeMenuStatePacket.ACCEPTED) { var confirmed = pending; pending = null; pendingTicks = 0; complete(confirmed, "COMPLETED"); return; }
        if ((snapshot.replyStatus() == PigmeeMenuStatePacket.BUSY || snapshot.replyStatus() == PigmeeMenuStatePacket.STALE)
                && pending.confirmation == null && unchanged(pending) && pending.retries++ < MAX_RETRIES) {
            queue.addFirst(pending); pending = null; pendingTicks = 0; delay = 2;
        } else abort(unchanged(pending) ? "rejected" : "changed");
    }
    public void offer(int slot, int button, ClickType type) {
        if (menu == null || closing) return;
        if (queue.size() + (pending == null ? 0 : 1) >= CAPACITY) { notice("queue_full"); return; }
        queue.addLast(new Intent(slot, button, type.ordinal()));
    }
    public record Click(int slot, int button, ClickType type) {}
    /** Reserve the entire native click sequence before submitting its first step. */
    public java.util.List<java.util.concurrent.CompletableFuture<String>> track(java.util.List<Click> clicks) {
        if (menu == null || closing || clicks.isEmpty() || queue.size() + (pending == null ? 0 : 1) + clicks.size() > CAPACITY) return java.util.List.of();
        var results = new java.util.ArrayList<java.util.concurrent.CompletableFuture<String>>();
        for (var click : clicks) { var intent = new Intent(click.slot, click.button, click.type.ordinal()); intent.confirmation = new java.util.concurrent.CompletableFuture<>(); results.add(intent.confirmation); queue.addLast(intent); }
        return java.util.List.copyOf(results);
    }
    public boolean idle() { return pending == null && queue.isEmpty() && !closing; }
    /** Sequence advances in the caller only when a request is returned. */
    public PigmeeMenuClickPacket tick(int sequence) {
        if (noticeTicks > 0 && --noticeTicks == 0) notice = null;
        if (menu == null || closing) return null;
        if (pending != null) { if (++pendingTicks > CONFIRM_TICKS) abort("timeout"); return null; }
        if (delay > 0) { delay--; return null; }
        var next = queue.pollFirst(); if (next == null) return null;
        if (next.retries == 0) { next.target = target(next).copy(); next.carried = menu.carried().copy(); }
        else if (!unchanged(next)) { abort("changed"); return null; }
        pending = next; pendingSequence = sequence; pendingTicks = 0;
        return new PigmeeMenuClickPacket(menu.token(), menu.menuToken(), menu.revision(), sequence, next.slot, next.button, next.type);
    }
    public boolean close() {
        if (closing) return false;
        discard(); closing = true; return true;
    }
    public void clear() { discard(); menu = null; notice = null; noticeTicks = 0; }
    public String notice() { return notice; }
    private static void complete(Intent intent, String status) { if (intent != null && intent.confirmation != null) intent.confirmation.complete(status); }
    private void discard() { var sent = pending; var waiting = java.util.List.copyOf(queue); queue.clear(); pending = null; pendingTicks = 0; delay = 0; closing = false; complete(sent, "RESPONSE_UNKNOWN"); for (var intent : waiting) complete(intent, "CANCELED"); }
    private ItemStack target(Intent intent) { return intent.slot < 0 || intent.slot >= menu.slots().size() ? ItemStack.EMPTY : menu.slots().get(intent.slot).stack(); }
    private boolean unchanged(Intent intent) { return ItemStack.matches(intent.target, target(intent)) && ItemStack.matches(intent.carried, menu.carried()); }
    private void notice(String key) { notice = key; noticeTicks = 100; }
    private void abort(String key) { complete(pending, key.equals("timeout") ? "RESPONSE_UNKNOWN" : "STALE_STATE"); discard(); notice(key); }
}
