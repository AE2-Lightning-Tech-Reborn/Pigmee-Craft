package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.Arrays;
import java.util.HashSet;
import java.util.UUID;

/** Server-thread counters with fixed rolling windows; quantiles are computed only on request. */
final class PigmeePerformance {
    static final int SAMPLES = 256, ACTION_BODIES = 64, NATIVE_TASKS = 32, NAVIGATIONS = 8;
    static final class Timing {
        private final long[] values = new long[SAMPLES];
        private int next, size;
        private long count, last;
        void add(long nanos) { last = Math.max(0, nanos); values[next] = last; next = (next + 1) % SAMPLES; size = Math.min(SAMPLES, size + 1); count++; }
        long last() { return last; }
        JsonObject snapshot() {
            var result = new JsonObject(); result.addProperty("total_samples", count); result.addProperty("window_samples", size);
            if (size == 0) return result;
            long[] sorted = Arrays.copyOf(values, size); Arrays.sort(sorted); double sum = 0; for (long value : sorted) sum += value;
            result.addProperty("last_ms", last / 1_000_000.0); result.addProperty("mean_ms", sum / size / 1_000_000.0);
            result.addProperty("p50_ms", sorted[(int) Math.ceil(size * .5) - 1] / 1_000_000.0); result.addProperty("p95_ms", sorted[(int) Math.ceil(size * .95) - 1] / 1_000_000.0); result.addProperty("max_ms", sorted[size - 1] / 1_000_000.0); return result;
        }
    }
    static final class Body {
        final Timing tick = new Timing(), navigation = new Timing();
        int lastServerTick = -1;
        long syncBytes, syncMessages;
        final java.util.concurrent.atomic.AtomicLong viewerWireSent = new java.util.concurrent.atomic.AtomicLong(), viewerWireReceived = new java.util.concurrent.atomic.AtomicLong();
        volatile boolean viewerWireAvailable;
        void sync(int bytes) { syncBytes += bytes; syncMessages++; }
        JsonObject snapshot(PigmeeServerPlayer actor) {
            var result = new JsonObject(); result.add("tick", tick.snapshot()); result.add("navigation", navigation.snapshot());
            result.addProperty("sync_encoded_bytes", syncBytes); result.addProperty("sync_logical_messages", syncMessages);
            result.addProperty("sync_scope", "control_menu_snapshots_and_cross_dimension_frames_before_compression");
            result.addProperty("viewer_wire_bytes_available", viewerWireAvailable); result.addProperty("viewer_wire_sent_bytes", viewerWireSent.get()); result.addProperty("viewer_wire_received_bytes", viewerWireReceived.get()); result.addProperty("viewer_wire_scope", "entire_viewer_connection_during_control_including_owner_background_traffic");
            int loaded = 0; var center = actor.chunkPosition();
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) if (actor.serverLevel().getChunkSource().getChunkNow(center.x + x, center.z + z) != null) loaded++;
            result.addProperty("loaded_chunks_in_radius_2", loaded); result.addProperty("native_loading_source", "server_player"); return result;
        }
    }
    final Timing bodyTickTotal = new Timing(), queueDrain = new Timing();
    private final HashSet<UUID> actionBodies = new HashSet<>();
    private int actionTick = -1;
    private long budgetRefusals;
    boolean claim(UUID actor, int tick) {
        if (actionTick != tick) { actionTick = tick; actionBodies.clear(); }
        if (actionBodies.contains(actor)) return true;
        if (actionBodies.size() == ACTION_BODIES) { budgetRefusals++; return false; }
        actionBodies.add(actor); return true;
    }
    JsonObject snapshot(PigmeeActorManager manager) {
        var result = new JsonObject(); result.add("body_tick_total", bodyTickTotal.snapshot()); result.add("queue_drain", queueDrain.snapshot());
        result.addProperty("queue_length", manager.commandQueue().size()); result.addProperty("queue_peak", manager.commandQueue().peak()); result.addProperty("queue_capacity", 32); result.addProperty("queue_drain_per_tick", 8);
        result.addProperty("world_action_body_budget", ACTION_BODIES); result.addProperty("world_action_bodies_last_tick", actionBodies.size()); result.addProperty("budget_refusals", budgetRefusals);
        result.addProperty("world_action_tick", actionTick);
        result.addProperty("native_task_budget", NATIVE_TASKS); result.addProperty("native_tasks", manager.commands().nativeTaskCount(null)); result.addProperty("navigation_budget", NAVIGATIONS); result.addProperty("navigations", manager.commands().navigationCount(null));
        result.addProperty("navigation_nodes_per_body_tick", 16); result.addProperty("navigation_nodes_per_server_tick", NAVIGATIONS * 16); result.addProperty("configuration_steps_per_command", 8); return result;
    }
}
