package com.moakiee.pigmeecraft.client.workstation;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;

/** Connection-scoped receipts for the currently authorized proxy menu. */
final class PigmeeClientUi {
    private record Receipt(JsonObject request, CompletableFuture<JsonObject> result) {}
    private static final LinkedHashMap<String, Receipt> receipts = new LinkedHashMap<>();
    private static JsonObject result(String status) { var result = new JsonObject(); result.addProperty("status", status); return result; }
    static String string(JsonObject request, String field, int max) {
        if (!request.has(field) || !request.get(field).isJsonPrimitive() || !request.getAsJsonPrimitive(field).isString()) throw new IllegalArgumentException(field);
        String value = request.get(field).getAsString(); if (value.length() > max) throw new IllegalArgumentException(field); return value;
    }
    static String text(JsonObject request, String field) { String value = string(request, field, 256); if (value.isEmpty()) throw new IllegalArgumentException(field); return value; }
    static int integer(JsonObject request, String field, int min, int max) {
        if (!request.has(field) || !request.get(field).isJsonPrimitive() || !request.getAsJsonPrimitive(field).isNumber()) throw new IllegalArgumentException(field);
        int value = request.get(field).getAsBigDecimal().intValueExact(); if (value < min || value > max) throw new IllegalArgumentException(field); return value;
    }
    private static UUID window = UUID.randomUUID();
    static CompletableFuture<JsonObject> execute(JsonObject request) {
        try {
            integer(request, "protocol_version", 1, 1); String operation = text(request, "operation");
            // Only inspection can start a new window. Delayed clicks still carry the retired client_id.
            if (operation.equals("pigmee.ui_inspect") && receipts.size() >= 128
                    && receipts.values().stream().allMatch(receipt -> receipt.result.isDone())) {
                receipts.clear();
                window = UUID.randomUUID();
            }
            UUID client = window;
            if (operation.equals("pigmee.ui_action")) {
                if (!client.toString().equals(text(request, "client_id"))) return CompletableFuture.completedFuture(result("SOURCE_DISCONNECTED"));
                String id = text(request, "request_id"); var previous = receipts.get(id);
                if (previous != null) return previous.request.equals(request) ? previous.result.thenApply(JsonObject::deepCopy) : CompletableFuture.completedFuture(result("REQUEST_CONFLICT"));
                if (receipts.size() >= 128) return CompletableFuture.completedFuture(result("QUEUE_FULL"));
                var completed = new CompletableFuture<JsonObject>(); receipts.put(id, new Receipt(request.deepCopy(), completed));
                try {
                    var screen = screen(request);
                    if (screen == null) completed.complete(result("UI_UNAVAILABLE"));
                    else screen.uiAction(client, request).whenComplete((response, failure) -> { var reply = failure == null ? response.deepCopy() : result("RESPONSE_UNKNOWN"); reply.addProperty("request_id", id); completed.complete(reply); });
                } catch (RuntimeException invalid) { completed.complete(result("INVALID_REQUEST")); }
                return completed.thenApply(JsonObject::deepCopy);
            }
            var screen = screen(request); if (screen == null) return CompletableFuture.completedFuture(result("UI_UNAVAILABLE"));
            var snapshot = screen.uiInspect(client);
            snapshot.addProperty("ui_receipts_remaining", 128 - receipts.size());
            if (request.has("screenshot") && (!request.get("screenshot").isJsonPrimitive() || !request.getAsJsonPrimitive("screenshot").isBoolean())) throw new IllegalArgumentException("screenshot");
            if (!request.has("screenshot") || !request.get("screenshot").getAsBoolean() || !snapshot.get("status").getAsString().equals("COMPLETED")) return CompletableFuture.completedFuture(snapshot);
            return screen.uiScreenshot().thenApply(image -> { if (!image.get("status").getAsString().equals("COMPLETED")) return image; snapshot.add("screenshot", image.get("screenshot")); return snapshot; });
        } catch (RuntimeException invalid) { return CompletableFuture.completedFuture(result("INVALID_REQUEST")); }
    }
    private static PigmeeControlScreen screen(JsonObject request) {
        var mc = Minecraft.getInstance(); var state = PigmeeControlScreen.renderState();
        return state != null && state.actor().toString().equals(text(request, "actor_id")) && mc.screen instanceof PigmeeControlScreen screen ? screen : null;
    }
    static void clear() { window = UUID.randomUUID(); var old = java.util.List.copyOf(receipts.values()); receipts.clear(); for (var receipt : old) receipt.result.complete(result("SOURCE_DISCONNECTED")); }
}
