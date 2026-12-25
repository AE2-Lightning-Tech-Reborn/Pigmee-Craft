package com.moakiee.pigmeecraft.client.workstation;

import com.google.gson.JsonObject;
import com.moakiee.pigmeecraft.workstation.PigmeeCommandPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeCommandReplyPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeHttpEndpoint;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PigmeeClientHttpGateway {
    private record Pending(ClientPacketListener connection, CompletableFuture<JsonObject> future, long deadline) {}
    private static final Map<UUID, Pending> pending = new HashMap<>();
    private static PigmeeHttpEndpoint endpoint;
    private static com.moakiee.pigmeecraft.workstation.PigmeeEventStream events;
    private static ClientPacketListener connection;
    private static net.minecraft.client.multiplayer.ClientLevel level;
    private static UUID transportId = UUID.randomUUID();
    private static boolean attempted;
    public static int port() { return endpoint == null ? -1 : endpoint.port(); }
    private static String worldId;
    private static void receiveEvent(String json) {
        var mc = Minecraft.getInstance();
        if (events == null || mc.player == null || connection != mc.getConnection() || level != mc.level) return;
        try {
            var data = PigmeeHttpEndpoint.parse(json);
            String type = data.get("type").getAsString();
            if (type.equals("connection")) {
                worldId = data.get("world_id").getAsString();
                events.bindWorld(worldId);
                data.addProperty("transport_id", transportId.toString());
                data.addProperty("dimension", level.dimension().location().toString());
            }
            UUID actor = data.has("actor_id") ? UUID.fromString(data.get("actor_id").getAsString()) : null;
            if (data.has("event_sequence")) data.add("server_event_sequence", data.get("event_sequence"));
            events.publish(type, mc.player.getUUID(), actor, data);
        } catch (RuntimeException invalid) {
            events.publish("resync_required", mc.player.getUUID(), null, result("RESYNC_REQUIRED"));
        }
    }
    private static JsonObject result(String status) { var result = new JsonObject(); result.addProperty("status", status); return result; }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        var mc = Minecraft.getInstance();
        if (connection != mc.getConnection() || level != mc.level) { clear(); connection = mc.getConnection(); level = mc.level; }
        if (connection != null && mc.player != null && mc.level != null && !attempted) {
            attempted = true;
            start(mc);
        }
        long now = System.nanoTime();
        for (var entry : java.util.List.copyOf(pending.entrySet())) if (entry.getValue().deadline < now || entry.getValue().future.isDone()) {
            pending.remove(entry.getKey()); entry.getValue().future.complete(result("RESPONSE_UNKNOWN"));
        }
    }

    private static void start(Minecraft mc) {
        try {
            var settings = com.moakiee.pigmeecraft.workstation.PigmeeGatewaySettings.client();
            if (!settings.enabled()) return;
            String token = com.moakiee.pigmeecraft.workstation.PigmeeGatewaySettings.loadClientToken(settings);
            if (token == null) {
                com.mojang.logging.LogUtils.getLogger().warn(
                        "Pigmee client HTTP enabled, but no token was found in PIGMEE_CLIENT_HTTP_TOKEN or {}. Put a single 32+ character secret token in that file and rejoin.",
                        settings.tokenPath() == null ? "<unset>" : settings.tokenPath().toAbsolutePath());
            } else if (mc.player != null) {
                UUID currentTransport = transportId;
                events = new com.moakiee.pigmeecraft.workstation.PigmeeEventStream();
                endpoint = new PigmeeHttpEndpoint(settings.port(), Map.of(token, mc.player.getUUID()), (owner, request) -> submit(request, currentTransport), events);
                PacketDistributor.sendToServer(new PigmeeCommandPacket(currentTransport, "{\"operation\":\"events.subscribe\"}"));
                com.mojang.logging.LogUtils.getLogger().info("Pigmee client HTTP listening on loopback port {}", endpoint.port());
            }
        } catch (Exception failure) {
            if (endpoint != null) { endpoint.close(); endpoint = null; }
            if (events != null) { events.close(); events = null; }
            com.mojang.logging.LogUtils.getLogger().error(
                    "Pigmee client HTTP disabled ({}). Check workstation.api port and token file, then rejoin.",
                    failure.getClass().getSimpleName());
        }
    }

    private static CompletableFuture<JsonObject> submit(JsonObject request, UUID expectedTransport) {
        var future = new CompletableFuture<JsonObject>(); var copy = request.deepCopy();
        Minecraft.getInstance().execute(() -> {
            var mc = Minecraft.getInstance();
            if (!expectedTransport.equals(transportId) || endpoint == null || connection == null || connection != mc.getConnection() || mc.player == null) { future.complete(result("SOURCE_DISCONNECTED")); return; }
            if (copy.toString().length() > 8192) { future.complete(result("REQUEST_TOO_LARGE")); return; }
            String operation = copy.has("operation") && copy.get("operation").isJsonPrimitive() ? copy.get("operation").getAsString() : "";
            if (operation.equals("events.subscribe")) { future.complete(result("UNSUPPORTED_OPERATION")); return; }
            if (operation.equals("pigmee.ui_inspect") || operation.equals("pigmee.ui_action")) {
                if (copy.has("world_id") && (worldId == null || !new com.google.gson.JsonPrimitive(worldId).equals(copy.get("world_id")))) {
                    future.complete(result("STALE_SERVER"));
                    return;
                }
                PigmeeClientUi.execute(copy).whenComplete((response, failure) -> future.complete(!expectedTransport.equals(transportId)
                        ? result("SOURCE_DISCONNECTED") : failure == null ? response : result("RESPONSE_UNKNOWN"))); return;
            }
            if (pending.size() >= 32) { future.complete(result("QUEUE_FULL")); return; }
            UUID id = UUID.randomUUID(); pending.put(id, new Pending(connection, future, System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5)));
            PacketDistributor.sendToServer(new PigmeeCommandPacket(id, copy.toString()));
        });
        return future;
    }
    public static void receive(PigmeeCommandReplyPacket packet) {
        if (transportId.equals(packet.correlation())) { receiveEvent(packet.json()); return; }
        var request = pending.remove(packet.correlation());
        if (request != null && request.connection == Minecraft.getInstance().getConnection()) {
            try { request.future.complete(PigmeeHttpEndpoint.parse(packet.json())); }
            catch (RuntimeException invalid) { request.future.complete(result("INVALID_RESPONSE")); }
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); connection = null; }
    private static void clear() {
        transportId = UUID.randomUUID();
        worldId = null;
        PigmeeClientUi.clear();
        if (endpoint != null) endpoint.close(); endpoint = null;
        if (events != null) events.close(); events = null;
        attempted = false;
        for (var request : pending.values()) request.future.complete(result("SOURCE_DISCONNECTED")); pending.clear();
    }
}
