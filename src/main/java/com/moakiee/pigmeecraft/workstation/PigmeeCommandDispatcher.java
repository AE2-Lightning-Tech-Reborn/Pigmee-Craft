package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.MinecraftServer;

/** One server-thread ledger and control authority for every automation transport. */
public final class PigmeeCommandDispatcher {
    private final MinecraftServer server;
    private final PigmeeActorManager manager;
    private final PigmeeTaskStore taskStore;
    private final UUID epoch = UUID.randomUUID();
    private final Map<UUID, Window> windows = new HashMap<>();
    private final Map<UUID, Control> controls = new HashMap<>();
    private final Map<UUID, PigmeeNavigation> navigation = new HashMap<>();
    private final Map<UUID, PigmeeNativeTask> nativeTasks = new HashMap<>();
    private final Map<String, Receipt> receipts = new HashMap<>();
    private final Map<UUID, String> lastTaskStatuses = new HashMap<>();
    private final java.util.Set<UUID> transitioning = new java.util.HashSet<>();
    private boolean closed;
    private Object ae2Operations;
    private int recipeGeneration;
    int recipeGeneration() { return recipeGeneration; }
    void recipesReloaded() { recipeGeneration++; if (ae2Operations != null) ((PigmeeAe2Operations) ae2Operations).recipesReloaded((actor, snapshot) -> recordTask(actor, snapshot, null, "AE2_CRAFT")); }
    private static final int MAX_RECEIPTS = 1024;
    private static final Set<String> STOP_OPERATIONS = Set.of("pigmee.stop", "pigmee.cancel", "ae2.cancel", "pigmee.menu_close");
    private static final class Window {
        final UUID id;
        final Set<String> keys = new HashSet<>();
        Window(UUID id) { this.id = id; }

        // Keep room for cancellation and for releasing every owned body after ordinary writes fill the window.
        boolean accepts(String op, JsonObject request) {
            if (keys.size() < MAX_RECEIPTS) return true;
            if (op.equals("pigmee.release")) return keys.size() < MAX_RECEIPTS + 64 + 256;
            boolean release = (op.equals("pigmee.break") || op.equals("pigmee.use_item"))
                    && request.has("mode") && "release".equals(text(request, "mode"));
            return keys.size() < MAX_RECEIPTS + 64 && (release || STOP_OPERATIONS.contains(op));
        }
    }
    private record Receipt(UUID windowKey, JsonObject request, JsonObject result) {}
    private static final class Control {
        final UUID owner, token = UUID.randomUUID();
        final PigmeeCommandSource source;
        final PigmeeServerPlayer actor;
        int heartbeatSequence;
        int deadline, actionTick = -1, inputTick = -1;
        String actionResult = "ready";
        PigmeeNavigation navigation;
        PigmeeNativeTask nativeTask;
        net.minecraft.world.inventory.AbstractContainerMenu menu;
        UUID menuId;
        int menuRevision;
        java.util.List<net.minecraft.world.inventory.Slot> menuLayout;
        java.util.List<net.minecraft.world.item.ItemStack> menuItems;
        net.minecraft.world.item.ItemStack carried;
        Control(PigmeeCommandSource source, PigmeeServerPlayer actor, int now) { this.source = source; this.owner = source.owner(); this.actor = actor; deadline = now + 200; }
    }
    PigmeeCommandDispatcher(MinecraftServer server, PigmeeActorManager manager) {
        this.server = server; this.manager = manager;
        taskStore = server.overworld().getDataStorage().computeIfAbsent(PigmeeTaskStore.FACTORY, PigmeeTaskStore.KEY);
    }
    public UUID epoch() { return epoch; }
    private UUID epoch(PigmeeCommandSource source) {
        var window = windows.get(source.windowKey());
        return window == null ? epoch : window.id;
    }
    void openClient(PigmeeCommandSource source) {
        // A disconnected client's requests must stay invalid after its receipts are reclaimed.
        windows.computeIfAbsent(source.windowKey(), ignored -> new Window(UUID.randomUUID()));
    }
    void disconnectClient(UUID owner, UUID controller) {
        var key = PigmeeCommandSource.clientKey(owner, controller);
        for (var control : java.util.List.copyOf(controls.values())) {
            if (control.source.windowKey().equals(key)) revoke(control.actor.getUUID());
        }
        clearWindow(key);
    }
    private void clearWindow(UUID key) {
        Window previous = windows.remove(key);
        if (previous != null) previous.keys.forEach(receipts::remove);
    }
    static JsonObject result(String status) { var result = new JsonObject(); result.addProperty("status", status); return result; }
    static String text(JsonObject object, String key) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive() || !object.get(key).getAsJsonPrimitive().isString()) throw new IllegalArgumentException(key);
        String value = object.get(key).getAsString();
        if (value.isEmpty() || value.length() > 256) throw new IllegalArgumentException(key);
        return value;
    }
    static int integer(JsonObject object, String key, int min, int max) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive() || !object.get(key).getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(key);
        int value = object.get(key).getAsBigDecimal().intValueExact();
        if (value < min || value > max) throw new IllegalArgumentException(key);
        return value;
    }
    static double number(JsonObject object, String key, double min, double max) {
        if (!object.has(key) || !object.get(key).isJsonPrimitive() || !object.get(key).getAsJsonPrimitive().isNumber()) throw new IllegalArgumentException(key);
        double value = object.get(key).getAsDouble();
        if (!Double.isFinite(value) || value < min || value > max) throw new IllegalArgumentException(key);
        return value;
    }
    public JsonObject execute(UUID owner, JsonObject request) {
        return owner == null ? result("INVALID_REQUEST") : execute(PigmeeCommandSource.internal(owner), request);
    }
    public JsonObject execute(PigmeeCommandSource source, JsonObject request) {
        if (!server.isSameThread()) throw new IllegalStateException("Commands require the server thread");
        if (closed || !server.isRunning()) return result("SERVER_STOPPED");
        String receiptKey = null;
        UUID owner = source.owner();
        try {
            if (owner == null || request.toString().length() > 32_768 || integer(request, "protocol_version", 1, 1) != 1) return result("INVALID_REQUEST");
            if (request.has("world_id") && !manager.worldId().equals(text(request, "world_id"))) return result("STALE_SERVER");
            String operation = text(request, "operation");
            UUID requestedActor = request.has("actor_id") ? UUID.fromString(text(request, "actor_id")) : null;
            if (!source.permits(requestedActor, operation) && !operation.equals("capabilities")) return result("NO_CONTROL");
            if (!source.connected().getAsBoolean()) return result("SOURCE_DISCONNECTED");
            if (operation.equals("pigmee.ui_inspect") || operation.equals("pigmee.ui_action")) return requestedActor != null && manager.ownedBy(requestedActor, owner) ? result("CLIENT_REQUIRED") : result("NO_CONTROL");
            boolean read = operation.equals("capabilities") || operation.equals("pigmee.list") || operation.equals("pigmee.status")
                    || operation.equals("pigmee.receipt") || operation.equals("pigmee.menu")
                    || operation.equals("pigmee.new_window")
                    || operation.equals("ae2.inventory") || operation.equals("ae2.task_status") || operation.equals("ae2.pattern_providers") || operation.equals("configuration.describe")
                    || operation.equals("pigmee.task_status") || operation.equals("pigmee.hazards") || operation.equals("machine.describe")
                    || operation.equals("pigmee.observe") || operation.equals("pigmee.inspect") || operation.equals("recipes.query") || operation.equals("recipes.inspect");
            boolean sequencedHeartbeat = operation.equals("pigmee.heartbeat") && request.has("sequence") && !request.has("request_id");
            if (!read) {
                boolean currentWindow = epoch(source).toString().equals(text(request, "server_id"));
                if (!sequencedHeartbeat) {
                    String key = owner + ":" + text(request, "request_id");
                    var previous = receipts.get(key);
                    if (previous != null) {
                        boolean sameController = previous.windowKey.equals(source.windowKey());
                        if (!currentWindow && (sameController || !previous.request.equals(request))) return result("STALE_SERVER");
                        if (!previous.request.equals(request)) return result("REQUEST_CONFLICT");
                        if (!sameController && (operation.equals("pigmee.acquire") || operation.equals("pigmee.transfer_control"))) return result("REQUEST_CONFLICT");
                        return previous.result.deepCopy();
                    }
                    if (!currentWindow) return result("STALE_SERVER");
                    if (!onlinePolicy(source)) return result("OWNER_OFFLINE");
                    var window = windows.computeIfAbsent(source.windowKey(), ignored -> new Window(epoch));
                    if (!window.accepts(operation, request)) {
                        var full = result("QUEUE_FULL");
                        full.addProperty("reason", "receipt_capacity");
                        return full;
                    }
                    receiptKey = key;
                    window.keys.add(key);
                    receipts.put(key, new Receipt(source.windowKey(), request.deepCopy(), result("ACCEPTED")));
                } else if (!currentWindow) return result("STALE_SERVER");
            }
            var response = dispatch(source, operation, request);
            if (requestedActor != null && response.has("task_id")) recordTask(requestedActor, response, source, operation.startsWith("ae2.") ? "AE2_CRAFT" : operation.equals("pigmee.move_to") ? "NAVIGATE" : "NATIVE");
            if (requestedActor != null && operation.startsWith("ae2.") && request.has("task_id") && !operation.equals("ae2.forget_task") && ae2Operations != null
                    && !java.util.Set.of("STALE_STATE", "STALE_SESSION", "BUSY").contains(response.get("status").getAsString()) && !response.has("restored_diagnostic")) {
                var diagnostic = operation.equals("ae2.task_status") ? response : ((PigmeeAe2Operations) ae2Operations).task(requestedActor, request, false);
                if (!diagnostic.get("status").getAsString().equals("STALE_STATE")) { var snapshot = diagnostic.deepCopy(); snapshot.add("task_id", request.get("task_id")); recordTask(requestedActor, snapshot, source, "AE2_CRAFT"); }
            }
            if (requestedActor != null) { var control = controls.get(requestedActor); if (control != null) recordControlTasks(control); }
            if (response.toString().length() > 30_000) response = result("RESPONSE_TOO_LARGE");
            if (receiptKey != null && epoch(source).toString().equals(text(request, "server_id"))) {
                response.addProperty("request_id", text(request, "request_id"));
                receipts.put(receiptKey, new Receipt(source.windowKey(), request.deepCopy(), response.deepCopy()));
            }
            return response;
        } catch (IllegalArgumentException | ArithmeticException invalid) {
            var response = result("INVALID_REQUEST");
            if (receiptKey != null && receipts.containsKey(receiptKey)) receipts.put(receiptKey, new Receipt(source.windowKey(), request.deepCopy(), response.deepCopy()));
            return response;
        } catch (RuntimeException failure) {
            com.mojang.logging.LogUtils.getLogger().error("Pigmee command failed", failure);
            var response = result("OPERATION_FAILED");
            // A native callback can fail after changing inventory. Retain the outcome rather than retry it.
            if (receiptKey != null && receipts.containsKey(receiptKey)) receipts.put(receiptKey, new Receipt(source.windowKey(), request.deepCopy(), response.deepCopy()));
            return response;
        }
    }
    private JsonObject status(UUID id) {
        var response = PigmeeStatusQueries.describe(manager, id); var manual = manager.controls().controller(id); var control = controls.get(id);
        response.addProperty("control", manual != null ? "MANUAL" : control != null ? "AI" : "IDLE");
        response.addProperty("control_source", manual != null ? "game_connection" : control != null ? control.source.path() : "none");
        if (manual != null) response.addProperty("controller_id", manual.getUUID().toString());
        if (control != null) { response.addProperty("native_result", control.actionResult); response.addProperty("controller_id", control.source.controller().toString()); }
        return response;
    }
    private JsonObject listActors(PigmeeCommandSource source, JsonObject request) {
        int offset = request.has("offset") ? integer(request, "offset", 0, PigmeeActorStore.MAX_RECORDS) : 0;
        int limit = request.has("limit") ? integer(request, "limit", 1, 16) : 16;
        boolean summary = PigmeeTargetActions.bool(request, "summary", false);
        var state = request.has("state") ? PigmeeActorStore.State.valueOf(text(request, "state")) : null;
        var actors = new JsonArray();
        int total = 0;
        int remaining = 29_000;
        boolean full = false;
        for (var record : manager.store.records.values()) {
            if (!record.owner.equals(source.owner()) || !source.permits(record.id, "pigmee.list")
                    || state != null && record.state != state) continue;
            if (total++ < offset || full || actors.size() == limit) continue;
            var entry = status(record.id);
            if (summary) entry.keySet().retainAll(Set.of("actor_id", "name", "state", "variant", "dimension", "control"));
            int size = entry.toString().length() + 1;
            if (size > remaining) {
                if (actors.isEmpty()) return result("RESPONSE_TOO_LARGE");
                full = true;
                continue;
            }
            actors.add(entry);
            remaining -= size;
        }
        var response = result("COMPLETED");
        response.add("actors", actors);
        response.addProperty("total", total);
        if (offset + actors.size() < total) response.addProperty("next_offset", offset + actors.size());
        return response;
    }
    private JsonObject dispatch(PigmeeCommandSource source, String operation, JsonObject request) {
        UUID owner = source.owner();
        if (operation.equals("capabilities")) {
            var response = result("COMPLETED"); response.addProperty("protocol_version", 1); response.addProperty("server_id", epoch(source).toString());
            response.addProperty("world_id", manager.worldId());
            response.addProperty("entry_type", source.path().equals("client") ? "client_http" : "server_http");
            response.addProperty("client_connected", source.path().equals("client") && source.connected().getAsBoolean());
            var types = new JsonArray();
            if (source.permits(null, "pigmee.status")) {
                for (String type : new String[]{"lease", "loading", "task", "death"}) types.add(type);
            }
            if (source.path().equals("client")) types.add("connection");
            response.addProperty("events_supported", !types.isEmpty());
            response.add("event_types", types);
            response.addProperty("controller_id", source.controller().toString()); response.addProperty("control_source", source.path()); response.addProperty("offline_allowed", source.allowOffline() && com.moakiee.pigmeecraft.config.PigmeeCommonConfig.allowOfflineWorkstationTasks());
            var window = windows.get(source.windowKey());
            response.addProperty("receipt_capacity", MAX_RECEIPTS);
            response.addProperty("receipts_remaining", Math.max(0, MAX_RECEIPTS - (window == null ? 0 : window.keys.size())));
            response.addProperty("sequenced_heartbeat", true);
            response.addProperty("lease_ticks", 200);
            response.addProperty("task_history_per_actor", PigmeeTaskStore.PER_ACTOR); response.addProperty("task_history_capacity", PigmeeTaskStore.CAPACITY);
            response.addProperty("native_task_budget", PigmeePerformance.NATIVE_TASKS); response.addProperty("navigation_budget", PigmeePerformance.NAVIGATIONS); response.addProperty("world_action_body_budget", PigmeePerformance.ACTION_BODIES);
            response.addProperty("recipe_generation", recipeGeneration);
            var operations = new JsonArray();
            for (String name : new String[] {"pigmee.list", "pigmee.status", "pigmee.receipt", "pigmee.new_window", "pigmee.acquire", "pigmee.release", "pigmee.heartbeat", "pigmee.observe",
                    "pigmee.select_slot", "pigmee.input", "pigmee.interact", "pigmee.stop", "pigmee.menu", "pigmee.menu_click", "pigmee.menu_close"}) operations.add(name);
            operations.add("pigmee.move_to"); operations.add("pigmee.task_status"); operations.add("pigmee.cancel"); operations.add("pigmee.toggle_flight");
            operations.add("recipes.query"); operations.add("recipes.inspect");
            operations.add("pigmee.inspect");
            for (String name : new String[]{"pigmee.place", "pigmee.break", "pigmee.interact_entity", "pigmee.use_item", "pigmee.wait", "pigmee.transfer"}) operations.add(name);
            for (String name : new String[]{"configuration.describe", "configuration.apply", "pigmee.configure"}) operations.add(name);
            operations.add("pigmee.transfer_control");
            if (source.path().equals("client")) {
                operations.add("pigmee.ui_inspect");
                operations.add("pigmee.ui_action");
            }
            if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) for (String name : new String[]{"pigmee.hazards", "machine.describe", "machine.configure"}) operations.add(name);
            if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) for (String name : new String[] {"ae2.inventory", "ae2.transfer", "ae2.craft_manual", "ae2.encode_pattern", "ae2.pattern_providers", "ae2.install_pattern", "ae2.remove_pattern", "ae2.plan_craft", "ae2.craft", "ae2.task_status", "ae2.forget_task", "ae2.cancel"}) operations.add(name);
            var permitted = new JsonArray(); for (var name : operations) if (source.permits(null, name.getAsString())) permitted.add(name); operations = permitted;
            int offset = request.has("offset") ? integer(request, "offset", 0, operations.size()) : 0;
            response.add("supported_operations", operations); response.add("operation_descriptions", PigmeeOperationDescriptions.describeAll(operations, offset));
            if (offset + 16 < operations.size()) response.addProperty("next_offset", offset + 16); return response;
        }
        if (operation.equals("pigmee.receipt")) {
            if (request.has("server_id") && !epoch(source).toString().equals(text(request, "server_id"))) return result("STALE_SERVER");
            var receipt = receipts.get(owner + ":" + text(request, "original_request_id"));
            if (receipt != null && receipt.request.has("actor_id") && !source.permits(UUID.fromString(text(receipt.request, "actor_id")), "pigmee.receipt")) return result("NO_CONTROL");
            return receipt == null ? result("REQUEST_UNKNOWN") : receipt.result.deepCopy();
        }
        if (operation.equals("pigmee.new_window")) {
            if (!epoch(source).toString().equals(text(request, "server_id"))) return result("STALE_SERVER");
            var key = source.windowKey();
            clearWindow(key);
            UUID next = UUID.randomUUID();
            windows.put(key, new Window(next));
            for (var control : java.util.List.copyOf(controls.values())) {
                if (control.source.windowKey().equals(key)) revoke(control.actor.getUUID());
            }
            var response = result("COMPLETED"); response.addProperty("server_id", next.toString()); return response;
        }
        if (operation.equals("pigmee.list")) return listActors(source, request);
        if (operation.equals("pigmee.release") && !request.has("actor_id")) {
            UUID session = UUID.fromString(text(request, "session_id"));
            Control matched = null;
            for (var candidate : controls.values()) {
                if (candidate.token.equals(session)) { matched = candidate; break; }
            }
            if (matched == null || !matched.owner.equals(owner) || !matched.source.controller().equals(source.controller())
                    || !matched.source.path().equals(source.path()) || !current(matched)
                    || !source.permits(matched.actor.getUUID(), operation)) return result("STALE_SESSION");
            if (request.has("generation") && !matched.token.toString().equals(text(request, "generation"))) return result("STALE_SESSION");
            revoke(matched.actor.getUUID());
            return result("COMPLETED");
        }
        if (operation.equals("pigmee.task_status") && !request.has("actor_id")) {
            UUID taskId = UUID.fromString(text(request, "task_id"));
            UUID resolved = resolveTaskActor(source, taskId);
            if (resolved == null) return result("STALE_STATE");
            return queryTask(resolved, request, taskId);
        }
        if ((operation.equals("pigmee.cancel") || operation.equals("ae2.cancel")) && !request.has("actor_id")) {
            UUID taskId = UUID.fromString(text(request, "task_id"));
            UUID resolved = resolveTaskActor(source, taskId);
            if (resolved == null) return result("STALE_STATE");
            request = request.deepCopy();
            request.addProperty("actor_id", resolved.toString());
        }
        UUID id = UUID.fromString(text(request, "actor_id"));
        if (!manager.ownedBy(id, owner) || !source.permits(id, operation)) return result("NO_CONTROL");
        if (operation.equals("pigmee.task_status")) {
            return queryTask(id, request, UUID.fromString(text(request, "task_id")));
        }
        if (operation.equals("ae2.task_status") || operation.equals("ae2.forget_task")) {
            if (!com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) return result("AE2_UNAVAILABLE");
            var response = ae2Operations == null ? result("STALE_STATE") : ((PigmeeAe2Operations) ae2Operations).task(id, request, operation.equals("ae2.forget_task"));
            if (response.get("status").getAsString().equals("STALE_STATE")) {
                var saved = taskStore.query(id, UUID.fromString(text(request, "task_id")));
                if (saved != null && saved.get("kind").getAsString().equals("AE2_CRAFT")) {
                    if (operation.equals("ae2.forget_task")) { taskStore.forget(id, UUID.fromString(text(request, "task_id"))); return result("COMPLETED"); }
                    return saved;
                }
            }
            if (operation.equals("ae2.forget_task") && response.get("status").getAsString().equals("COMPLETED")) taskStore.forget(id, UUID.fromString(text(request, "task_id")));
            return response;
        }
        if (operation.equals("pigmee.status")) {
            var response = status(id); response.addProperty("status", "COMPLETED");
            var actor = manager.active(id); if (actor != null) {
                response.add("performance", actor.performance.snapshot(actor)); response.add("server_performance", manager.performance.snapshot(manager));
            }
            return response;
        }
        if (manager.death(id) != null) return result("ACTOR_DEAD");
        var actor = manager.active(id);
        if (operation.equals("pigmee.transfer_control")) {
            var previous = controls.get(id);
            if (previous == null || !previous.owner.equals(owner) || !current(previous) || !previous.token.toString().equals(text(request, "session_id"))
                    || !previous.token.toString().equals(text(request, "generation")) || !previous.source.controller().toString().equals(text(request, "previous_controller_id"))) return result("STALE_SESSION");
            if (actor == null || actor.processingAction()) return result("BUSY");
            revoke(id);
        }
        if (operation.equals("pigmee.acquire") || operation.equals("pigmee.transfer_control")) {
            if (transitioning.contains(id)) return result("BUSY");
            if (manager.controls().controlsActor(id)) return result("MANUAL_CONTROL");
            if (controls.containsKey(id)) return result("ALREADY_CONTROLLED");
            if (actor == null) actor = manager.activate(id);
            if (actor.processingAction() || actor.deactivationRequested() || !actor.isAlive() || actor.isRemoved()) return result("ACTOR_UNAVAILABLE");
            transitioning.add(id);
            try { actor.clearControlInput(); actor.stopUsingItem(); actor.breaking.cancel(); actor.closeContainer(); }
            finally { transitioning.remove(id); }
            if (manager.active(id) != actor || actor.deactivationRequested() || !actor.isAlive() || actor.isRemoved() || manager.controls().controlsActor(id)) return result("ACTOR_UNAVAILABLE");
            var control = new Control(source, actor, server.getTickCount()); controls.put(id, control);
            publishAiLease(control, operation.equals("pigmee.transfer_control") ? "transferred" : "acquired");
            var response = result("COMPLETED"); response.addProperty("session_id", control.token.toString()); response.addProperty("generation", control.token.toString()); response.addProperty("controller_id", source.controller().toString()); response.addProperty("control_source", source.path()); return response;
        }
        if (actor == null || actor.isRemoved() || actor.deactivationRequested()) return result("ACTOR_UNAVAILABLE");
        if (operation.equals("recipes.query") || operation.equals("recipes.inspect")) return PigmeeRecipeQueries.query(actor, operation, request);
        if (operation.equals("pigmee.observe")) return PigmeeWorldObservation.observe(actor, request);
        if (operation.equals("pigmee.inspect")) return PigmeeWorldObservation.inspect(actor, request);
        if (operation.equals("pigmee.hazards")) return net.neoforged.fml.ModList.get().isLoaded("mekanism") ? PigmeeMekanismOperations.hazards(actor) : result("MEKANISM_UNAVAILABLE");
        var control = controls.get(id);
        if (control == null || !control.owner.equals(owner) || !control.source.controller().equals(source.controller()) || !control.source.path().equals(source.path()) || !control.token.toString().equals(text(request, "session_id"))
                || !control.token.toString().equals(text(request, "generation")) || !current(control)) return result("STALE_SESSION");
        if (operation.equals("pigmee.heartbeat")) {
            if (request.has("sequence")) {
                if (request.has("request_id")) return result("INVALID_REQUEST");
                int sequence = integer(request, "sequence", 1, Integer.MAX_VALUE);
                if (sequence <= control.heartbeatSequence) return result("STALE_SEQUENCE");
                control.heartbeatSequence = sequence;
            }
            control.deadline = server.getTickCount() + 200;
            return result("COMPLETED");
        }
        if (operation.equals("pigmee.release")) { revoke(id); return result("COMPLETED"); }
        if (actor.processingAction() || control.actionTick == server.getTickCount() && !STOP_OPERATIONS.contains(operation)) return result("BUSY");
        boolean safetyRelease = STOP_OPERATIONS.contains(operation)
                || (operation.equals("pigmee.break") || operation.equals("pigmee.use_item")) && request.has("mode") && text(request, "mode").equals("release");
        boolean mutation = !safetyRelease && !java.util.Set.of("pigmee.menu", "pigmee.input", "configuration.describe", "machine.describe", "ae2.inventory", "ae2.pattern_providers").contains(operation);
        if (mutation && !manager.performance.claim(id, server.getTickCount())) return result("BUSY");
        if (!safetyRelease && java.util.Set.of("pigmee.wait", "pigmee.transfer", "pigmee.break", "pigmee.use_item").contains(operation) && nativeTaskCount(id) >= PigmeePerformance.NATIVE_TASKS) return result("QUEUE_FULL");
        if (operation.equals("pigmee.move_to") && navigationCount(id) >= PigmeePerformance.NAVIGATIONS) return result("QUEUE_FULL");
        control.actionTick = server.getTickCount();
        actor.beginAction(() -> current(control));
        try {
            if (operation.equals("pigmee.cancel")) {
                var task = control.nativeTask;
                if (task != null && task.id.toString().equals(text(request, "task_id"))) { task.cancel(actor, "CANCELED"); return task.snapshot(); }
                if (control.navigation != null && control.navigation.id.toString().equals(text(request, "task_id"))) { control.navigation.cancel(); return result("CANCELED"); }
                if (ae2Operations != null && source.permits(id, "ae2.cancel")) {
                    var ae2 = ((PigmeeAe2Operations) ae2Operations).execute(actor, "ae2.cancel", request);
                    if (!ae2.get("status").getAsString().equals("STALE_STATE")) return ae2;
                }
                return result("STALE_STATE");
            }
            if (control.nativeTask != null && control.nativeTask.running() && control.nativeTask.kind.equals("TRANSFER")
                    && !operation.equals("pigmee.stop") && !operation.equals("pigmee.menu")) return result("BUSY");
            if (operation.equals("pigmee.wait")) {
                int ticks = integer(request, "ticks", 1, 1200); stopTask(control); actor.clearControlInput(); actor.stopUsingItem(); actor.breaking.cancel();
                control.nativeTask = new PigmeeNativeTask(actor, "WAIT", ticks); nativeTasks.put(id, control.nativeTask);
                var response = control.nativeTask.snapshot(); response.addProperty("status", "ACCEPTED"); return response;
            }
            if (operation.equals("pigmee.transfer")) {
                var menu = actor.containerMenu;
                if (!menu.stillValid(actor) || !menuInReach(actor)) { actor.closeContainer(); return result("TARGET_CHANGED"); }
                menu.broadcastChanges(); if (!refreshMenu(control)) return result("STALE_SESSION");
                if (!control.menuId.toString().equals(text(request, "menu_id")) || integer(request, "window", 0, 100) != menu.containerId
                        || integer(request, "revision", 0, Integer.MAX_VALUE) != control.menuRevision) return result("STALE_STATE");
                if (menu.slots.size() > 256) return result("UNSUPPORTED_OPERATION");
                int sourceSlot = integer(request, "source_slot", 0, menu.slots.size() - 1), destination = integer(request, "destination_slot", 0, menu.slots.size() - 1), amount = integer(request, "amount", 1, 64);
                String validation = PigmeeNativeTask.validateTransfer(actor, sourceSlot, destination, amount);
                if (!validation.equals("COMPLETED")) return result(validation);
                if (!actor.nativeActionCurrent() || actor.containerMenu != menu) return result("STALE_SESSION");
                if (!refreshMenu(control) || control.menuRevision != integer(request, "revision", 0, Integer.MAX_VALUE)) return result("STALE_STATE");
                stopTask(control); actor.clearControlInput(); actor.stopUsingItem(); actor.breaking.cancel();
                control.nativeTask = PigmeeNativeTask.transfer(actor, sourceSlot, destination, amount); nativeTasks.put(id, control.nativeTask);
                var response = control.nativeTask.snapshot(); response.addProperty("status", "ACCEPTED"); return response;
            }
            if (operation.equals("pigmee.break") && request.has("mode") && text(request, "mode").equals("release")) {
                if (control.nativeTask != null && control.nativeTask.kind.equals("BREAK")) control.nativeTask.cancel(actor, "CANCELED");
                actor.breaking.cancel(); return result("COMPLETED");
            }
            if (operation.equals("pigmee.place") || operation.equals("pigmee.break") || operation.equals("pigmee.interact_entity") || operation.equals("pigmee.use_item")
                    || operation.equals("pigmee.interact") && request.has("kind")) {
                int budget = request.has("budget_ticks") ? integer(request, "budget_ticks", 1, 1200) : 1200;
                boolean release = operation.equals("pigmee.use_item") && request.has("mode") && text(request, "mode").equals("release");
                if (!release) { stopTask(control); actor.clearControlInput(); }
                var outcome = PigmeeTargetActions.execute(actor, operation, request); control.actionResult = outcome.nativeResult();
                var response = result(outcome.state()); response.addProperty("native_result", outcome.nativeResult()); response.add("details", outcome.details());
                if (release && control.nativeTask != null && control.nativeTask.running() && control.nativeTask.kind.equals("USE")) {
                    if (outcome.state().equals("COMPLETED")) control.nativeTask.complete(actor); else control.nativeTask.cancel(actor, "CANCELED");
                    response.addProperty("task_id", control.nativeTask.id.toString());
                } else if (outcome.state().equals("RUNNING")) {
                    control.nativeTask = new PigmeeNativeTask(actor, operation.equals("pigmee.break") ? "BREAK" : "USE", budget);
                    control.nativeTask.describe(outcome.details());
                    nativeTasks.put(id, control.nativeTask); response.addProperty("task_id", control.nativeTask.id.toString());
                }
                return response;
            }
            if (operation.equals("configuration.describe") || operation.equals("configuration.apply") || operation.equals("pigmee.configure")) {
                var configurationActor = actor;
                return PigmeeConfiguration.execute(actor, operation.equals("pigmee.configure") ? "configuration.apply" : operation, request, (op, parameters) -> {
                    if (!com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) return result("AE2_UNAVAILABLE");
                    if (ae2Operations == null) ae2Operations = new PigmeeAe2Operations();
                    return ((PigmeeAe2Operations) ae2Operations).execute(configurationActor, op, parameters);
                });
            }
            if (operation.equals("machine.describe") || operation.equals("machine.configure")) return net.neoforged.fml.ModList.get().isLoaded("mekanism") ? PigmeeMekanismOperations.execute(actor, operation, request) : result("MEKANISM_UNAVAILABLE");
            if (operation.equals("pigmee.move_to")) {
                stopTask(control);
                if (!actor.level().dimension().location().toString().equals(text(request, "dimension"))) return result("WRONG_DIMENSION");
                var target = new BlockPos(integer(request, "x", -30_000_000, 30_000_000), integer(request, "y", -20_000_000, 20_000_000), integer(request, "z", -30_000_000, 30_000_000));
                if (actor.distanceToSqr(target.getX() + .5, target.getY(), target.getZ() + .5) > 64 * 64) return result("OUT_OF_REACH");
                if (actor.containerMenu != actor.inventoryMenu) return result("NATIVE_MENU_OPEN");
                if (actor.getAbilities().flying || actor.hasIntrinsicPhaseFlight()) return result("GROUND_MODE_REQUIRED");
                if (control.navigation != null) control.navigation.cancel();
                actor.clearControlInput(); actor.stopUsingItem(); actor.breaking.cancel();
                control.navigation = new PigmeeNavigation(actor, target); navigation.put(id, control.navigation);
                if (!current(control)) { control.navigation.cancel(); return result("STALE_SESSION"); }
                var response = result(control.navigation.running() ? "ACCEPTED" : control.navigation.state()); response.addProperty("task_id", control.navigation.id.toString()); return response;
            }
            if (operation.equals("pigmee.toggle_flight")) {
                if (control.navigation != null) control.navigation.cancel();
                var outcome = PigmeeNativeActions.perform(actor, PigmeeControlActionPacket.TOGGLE_FLIGHT, actor.getInventory().selected, actor::nativeActionCurrent);
                var response = result(outcome.equals("flight_started") || outcome.equals("flight_stopped") ? "COMPLETED" : "BLOCKED"); response.addProperty("native_result", outcome); return response;
            }
            if (operation.startsWith("ae2.") || operation.startsWith("configuration.")) {
                if (!com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) return result("AE2_UNAVAILABLE");
                if (ae2Operations == null) ae2Operations = new PigmeeAe2Operations();
                return ((PigmeeAe2Operations) ae2Operations).execute(actor, operation, request);
            }
            if (operation.equals("pigmee.select_slot")) { int slot = integer(request, "slot", 0, 8); stopTask(control); return result(PigmeeNativeActions.perform(actor, PigmeeNativeActions.SELECT_SLOT, slot, actor::nativeActionCurrent).equals("selected") ? "COMPLETED" : "BLOCKED"); }
            if (operation.equals("pigmee.stop")) { stopTask(control); actor.clearControlInput(); actor.stopUsingItem(); actor.breaking.cancel(); return result("COMPLETED"); }
            if (operation.equals("pigmee.input")) {
                if (actor.containerMenu != actor.inventoryMenu) return result("BUSY");
                int flags = integer(request, "flags", 0, 127); float yaw = (float) number(request, "yaw", -360, 360), pitch = (float) number(request, "pitch", -90, 90);
                stopTask(control); actor.controlInput(flags, yaw, pitch);
                control.inputTick = server.getTickCount();
                control.deadline = server.getTickCount() + 40; return result("ACCEPTED");
            }
            if (operation.equals("pigmee.interact")) {
                if (request.has("sneaking") && (!request.get("sneaking").isJsonPrimitive() || !request.get("sneaking").getAsJsonPrimitive().isBoolean())) return result("INVALID_REQUEST");
                float yaw = (float) number(request, "yaw", -360, 360), pitch = (float) number(request, "pitch", -90, 90);
                int action = integer(request, "action", 1, 11);
                if (action == PigmeeNativeActions.OPEN_INVENTORY || action == PigmeeNativeActions.CLOSE_MENU) return result("UNSUPPORTED_OPERATION");
                boolean nativeRelease = control.nativeTask != null && control.nativeTask.running() && action == PigmeeNativeActions.RELEASE_USE && control.nativeTask.kind.equals("USE");
                if (!nativeRelease && control.nativeTask != null) control.nativeTask.cancel(actor, "CANCELED");
                if (control.navigation != null) control.navigation.cancel(); actor.clearControlInput();
                actor.setShiftKeyDown(request.has("sneaking") && request.get("sneaking").getAsBoolean());
                actor.setYRot(yaw); actor.setYHeadRot(actor.getYRot()); actor.setXRot(pitch);
                String outcome;
                try { outcome = PigmeeNativeActions.perform(actor, action, actor.getInventory().selected, actor::nativeActionCurrent); }
                finally { actor.setShiftKeyDown(false); }
                if (nativeRelease) { if (actor.nativeActionCurrent()) control.nativeTask.complete(actor); else control.nativeTask.cancel(actor, "CANCELED"); }
                control.actionResult = outcome;
                String status = switch (outcome) {
                    case "breaking" -> "RUNNING";
                    case "used", "menu_opened", "released", "swapped", "dropped", "attacked", "broken" -> "COMPLETED";
                    case "unloaded" -> "UNLOADED_TARGET";
                    case "out_of_reach" -> "OUT_OF_REACH";
                    case "busy", "cooldown" -> "BUSY";
                    default -> "BLOCKED";
                };
                var response = result(status); response.addProperty("native_result", outcome); return response;
            }
            if (operation.equals("pigmee.menu")) {
                if (!actor.containerMenu.stillValid(actor) || !menuInReach(actor)) { actor.closeContainer(); return result("TARGET_CHANGED"); }
                actor.containerMenu.broadcastChanges();
                if (!refreshMenu(control)) return result("STALE_SESSION");
                var response = result("COMPLETED"); response.addProperty("window", actor.containerMenu.containerId); response.addProperty("revision", control.menuRevision);
                response.addProperty("menu_id", control.menuId.toString());
                var slots = new JsonArray();
                if (actor.containerMenu.slots.size() > 256) return result("UNSUPPORTED_OPERATION");
                int offset = request.has("offset") ? integer(request, "offset", 0, actor.containerMenu.slots.size()) : 0;
                for (int i = offset; i < Math.min(offset + 32, actor.containerMenu.slots.size()); i++) {
                    var nativeSlot = actor.containerMenu.slots.get(i); var slot = item(nativeSlot.getItem()); slot.addProperty("slot", i);
                    slot.addProperty("inventory_index", nativeSlot.container == actor.getInventory() ? nativeSlot.getContainerSlot() : -1);
                    if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()) slot.addProperty("semantic", PigmeeAe2Operations.slotSemantic(actor, nativeSlot));
                    slots.add(slot);
                }
                if (offset + 32 < actor.containerMenu.slots.size()) response.addProperty("next_offset", offset + 32);
                response.add("slots", slots); response.add("carried", item(actor.containerMenu.getCarried())); return response;
            }
            if (operation.equals("pigmee.menu_click")) {
                var menu = actor.containerMenu;
                if (!menu.stillValid(actor) || !menuInReach(actor)) { actor.closeContainer(); return result("TARGET_CHANGED"); }
                menu.broadcastChanges();
                if (!refreshMenu(control)) return result("STALE_SESSION");
                if (control.menuId == null || !control.menuId.toString().equals(text(request, "menu_id")) || integer(request, "window", 0, 100) != menu.containerId
                        || integer(request, "revision", 0, Integer.MAX_VALUE) != control.menuRevision) return result("STALE_STATE");
                int slot = integer(request, "slot", 0, menu.slots.size() - 1), button = integer(request, "button", 0, 1);
                if (menu.slots.size() > 256) return result("UNSUPPORTED_OPERATION");
                if (control.navigation != null) control.navigation.cancel(); actor.clearControlInput(); actor.stopUsingItem(); actor.breaking.cancel();
                menu.clicked(slot, button, net.minecraft.world.inventory.ClickType.PICKUP, actor); menu.broadcastChanges();
                return result("COMPLETED");
            }
            if (operation.equals("pigmee.menu_close")) { actor.closeContainer(); control.menu = null; control.menuId = null; return result("COMPLETED"); }
            return result("UNSUPPORTED_OPERATION");
        } finally { actor.endAction(); }
    }
    static JsonObject item(net.minecraft.world.item.ItemStack stack) {
        var result = new JsonObject(); result.addProperty("item", BuiltInRegistries.ITEM.getKey(stack.getItem()).toString()); result.addProperty("count", stack.getCount());
        String components = stack.getComponentsPatch().toString();
        result.addProperty("components", components.substring(0, Math.min(components.length(), 128)));
        result.addProperty("components_truncated", components.length() > 128);
        result.addProperty("component_hash", Integer.toHexString(stack.getComponentsPatch().hashCode()));
        String name = stack.getHoverName().getString(); result.addProperty("display_name", name.substring(0, Math.min(name.length(), 128))); return result;
    }
    static boolean menuInReach(PigmeeServerPlayer actor) {
        return !com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2() || PigmeeAe2Operations.menuInReach(actor);
    }
    private boolean refreshMenu(Control control) {
        var menu = control.actor.containerMenu;
        if (control.menu != menu || control.menuLayout == null || !control.menuLayout.equals(menu.slots)) {
            control.menu = menu; control.menuLayout = java.util.List.copyOf(menu.slots); control.menuId = UUID.randomUUID(); control.menuRevision = 0; control.menuItems = null;
        }
        var items = menu.slots.stream().map(slot -> slot.getItem().copy()).toList(); var carried = menu.getCarried().copy();
        boolean changed = control.menuItems != null && (!net.minecraft.world.item.ItemStack.matches(control.carried, carried)
                || java.util.stream.IntStream.range(0, items.size()).anyMatch(index -> !net.minecraft.world.item.ItemStack.matches(items.get(index), control.menuItems.get(index))));
        if (changed) {
            if (control.menuRevision == Integer.MAX_VALUE) { control.menuId = UUID.randomUUID(); control.menuRevision = 0; }
            else control.menuRevision++;
        }
        control.menuItems = items; control.carried = carried;
        return control.actor.nativeActionCurrent() && control.actor.containerMenu == menu;
    }
    private boolean current(Control control) {
        var actor = control.actor;
        return !closed && controls.get(actor.getUUID()) == control && server.getTickCount() <= control.deadline && control.source.connected().getAsBoolean() && onlinePolicy(control.source)
                && manager.active(actor.getUUID()) == actor && actor.isAlive() && !actor.isRemoved() && !actor.deactivationRequested()
                && !manager.controls().controlsActor(actor.getUUID());
    }
    private boolean onlinePolicy(PigmeeCommandSource source) {
        return !source.path().equals("server") || server.getPlayerList().getPlayer(source.owner()) != null
                || source.allowOffline() && com.moakiee.pigmeecraft.config.PigmeeCommonConfig.allowOfflineWorkstationTasks();
    }
    boolean controlsActor(UUID id) { var control = controls.get(id); return control != null && current(control); }
    boolean revoke(UUID id) {
        if (ae2Operations != null) {
            ((PigmeeAe2Operations) ae2Operations).revoke(id);
            ((PigmeeAe2Operations) ae2Operations).diagnostics(id, (actor, snapshot) -> recordTask(actor, snapshot, controls.containsKey(actor) ? controls.get(actor).source : null, "AE2_CRAFT"));
        }
        var control = controls.remove(id); if (control == null) return false;
        if (control.navigation != null) control.navigation.cancel();
        transitioning.add(id);
        var actor = control.actor;
        try { if (control.nativeTask != null) control.nativeTask.cancel(actor, "CANCELED"); actor.clearControlInput(); actor.stopUsingItem(); actor.breaking.cancel(); actor.closeContainer(); }
        finally { recordControlTasks(control); publishAiLease(control, "released"); manager.controlReleased(actor); transitioning.remove(id); }
        return true;
    }
    private UUID resolveTaskActor(PigmeeCommandSource source, UUID taskId) {
        UUID owner = source.owner();
        for (var entry : nativeTasks.entrySet()) {
            if (entry.getValue().id.equals(taskId) && manager.ownedBy(entry.getKey(), owner) && source.permits(entry.getKey(), "pigmee.task_status")) return entry.getKey();
        }
        for (var entry : navigation.entrySet()) {
            if (entry.getValue().id.equals(taskId) && manager.ownedBy(entry.getKey(), owner) && source.permits(entry.getKey(), "pigmee.task_status")) return entry.getKey();
        }
        var storedActor = taskStore.actorFor(taskId);
        if (storedActor != null && manager.ownedBy(storedActor, owner) && source.permits(storedActor, "pigmee.task_status")) return storedActor;
        if (ae2Operations != null) {
            var probe = new JsonObject();
            probe.addProperty("task_id", taskId.toString());
            for (var actorId : manager.ids()) {
                if (!manager.ownedBy(actorId, owner) || !source.permits(actorId, "pigmee.task_status")) continue;
                var live = ((PigmeeAe2Operations) ae2Operations).task(actorId, probe, false);
                if (!live.get("status").getAsString().equals("STALE_STATE")) return actorId;
            }
        }
        return null;
    }
    private JsonObject queryTask(UUID id, JsonObject request, UUID taskId) {
        var nativeTask = nativeTasks.get(id);
        if (nativeTask != null && nativeTask.id.equals(taskId)) return nativeTask.snapshot();
        var task = navigation.get(id);
        if (task != null && task.id.equals(taskId)) return navigationSnapshot(task);
        if (ae2Operations != null) {
            var live = ((PigmeeAe2Operations) ae2Operations).task(id, request, false);
            if (!live.get("status").getAsString().equals("STALE_STATE")) { live.addProperty("task_id", taskId.toString()); live.addProperty("kind", "AE2_CRAFT"); return live; }
        }
        var saved = taskStore.query(id, taskId); return saved == null ? result("STALE_STATE") : saved;
    }
    private void publishAiLease(Control control, String action) {
        var data = new JsonObject();
        data.addProperty("action", action);
        data.addProperty("mode", "AI");
        data.addProperty("actor_id", control.actor.getUUID().toString());
        data.addProperty("session_id", control.token.toString());
        data.addProperty("generation", control.token.toString());
        data.addProperty("controller_id", control.source.controller().toString());
        data.addProperty("control_source", control.source.path());
        manager.events().publish("lease", control.owner, control.actor.getUUID(), data);
    }
    void tick() {
        for (var control : java.util.List.copyOf(controls.values())) {
            if (!current(control)) revoke(control.actor.getUUID());
            else if (!control.actor.processingAction()) {
                if (server.getTickCount() - control.inputTick > 5) control.actor.clearControlInput();
                control.actor.beginAction(() -> current(control));
                try {
                    if (control.navigation != null && control.navigation.running()) { long started = System.nanoTime(); try { control.navigation.tick(); } finally { control.actor.performance.navigation.add(System.nanoTime() - started); } control.inputTick = server.getTickCount(); control.actionResult = control.navigation.state(); }
                    boolean actionAllowed = !control.actor.breaking.active() && (control.nativeTask == null || !control.nativeTask.running() || !control.nativeTask.kind.equals("TRANSFER")) || manager.performance.claim(control.actor.getUUID(), server.getTickCount());
                    var outcome = actionAllowed ? control.actor.breaking.tick() : null; if (outcome != null) control.actionResult = outcome;
                    if (control.nativeTask != null && control.nativeTask.running()
                            && (!control.nativeTask.kind.equals("TRANSFER") || actionAllowed && control.actionTick != server.getTickCount())) {
                        if (control.nativeTask.kind.equals("TRANSFER")) control.actionTick = server.getTickCount();
                        control.nativeTask.tick(control.actor, outcome);
                    }
                    recordControlTasks(control);
                }
                finally { control.actor.endAction(); }
            }
        }
    }
    private void stopTask(Control control) {
        if (control.nativeTask != null) control.nativeTask.cancel(control.actor, "CANCELED");
        if (control.navigation != null) control.navigation.cancel();
        recordControlTasks(control);
        control.nativeTask = null; control.navigation = null;
    }
    int nativeTaskCount(UUID excluding) { return (int) controls.entrySet().stream().filter(entry -> !entry.getKey().equals(excluding) && entry.getValue().nativeTask != null && entry.getValue().nativeTask.running()).count(); }
    int navigationCount(UUID excluding) { return (int) controls.entrySet().stream().filter(entry -> !entry.getKey().equals(excluding) && entry.getValue().navigation != null && entry.getValue().navigation.running()).count(); }
    private static JsonObject navigationSnapshot(PigmeeNavigation task) {
        var response = result(task.state()); response.addProperty("task_id", task.id.toString()); response.addProperty("kind", "NAVIGATE"); response.addProperty("elapsed_ticks", task.elapsed());
        response.addProperty("x", task.target.getX()); response.addProperty("y", task.target.getY()); response.addProperty("z", task.target.getZ()); return response;
    }
    private void recordTask(UUID actor, JsonObject snapshot, PigmeeCommandSource source, String kind) {
        if (snapshot.has("restored_diagnostic")) return;
        var data = snapshot.deepCopy(); if (!data.has("kind")) data.addProperty("kind", kind); data.addProperty("origin_server_id", epoch.toString());
        if (source != null) { data.addProperty("controller_id", source.controller().toString()); data.addProperty("control_source", source.path()); } taskStore.record(actor, data);
        if (data.has("task_id") && data.has("status")) {
            try {
                UUID taskId = UUID.fromString(text(data, "task_id"));
                String state = text(data, "status");
                if (!state.equals(lastTaskStatuses.put(taskId, state))) {
                    if (lastTaskStatuses.size() > PigmeeTaskStore.CAPACITY) lastTaskStatuses.clear();
                    var record = manager.store.records.get(actor);
                    if (record != null) {
                        var event = data.deepCopy();
                        event.addProperty("actor_id", actor.toString());
                        manager.events().publish("task", record.owner, actor, event);
                    }
                }
            } catch (IllegalArgumentException ignored) {}
        }
    }
    private void recordControlTasks(Control control) {
        if (control.nativeTask != null) recordTask(control.actor.getUUID(), control.nativeTask.snapshot(), control.source, control.nativeTask.kind);
        if (control.navigation != null) recordTask(control.actor.getUUID(), navigationSnapshot(control.navigation), control.source, "NAVIGATE");
    }
    void shutdown() { closed = true; for (var id : java.util.List.copyOf(controls.keySet())) revoke(id); }
}
