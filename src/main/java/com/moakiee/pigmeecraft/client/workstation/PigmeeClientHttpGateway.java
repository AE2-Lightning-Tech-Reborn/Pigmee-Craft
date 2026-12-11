package com.moakiee.pigmeecraft.client.workstation;

import com.google.gson.JsonObject;
import com.moakiee.pigmeecraft.network.PigmeeNetwork;
import com.moakiee.pigmeecraft.workstation.PigmeeCommandPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeCommandReplyPacket;
import com.moakiee.pigmeecraft.workstation.PigmeeHttpEndpoint;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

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
    public static void publishClientEvent(String type, UUID actor, JsonObject data) {
        var stream = events;
        var player = Minecraft.getInstance().player;
        if (stream != null && player != null) stream.publish(type, player.getUUID(), actor, data);
    }
    private static JsonObject result(String status) { var result = new JsonObject(); result.addProperty("status", status); return result; }
    @SubscribeEvent public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        if (connection != mc.getConnection() || level != mc.level) { clear(); connection = mc.getConnection(); level = mc.level; }
        if (connection != null && mc.player != null && mc.level != null && !attempted) {
            var settings = com.moakiee.pigmeecraft.workstation.PigmeeGatewaySettings.client();
            if (settings.enabled()) {
                attempted = true;
                try {
                    String token = com.moakiee.pigmeecraft.workstation.PigmeeGatewaySettings.loadClientToken(settings);
                    if (token == null) {
                        com.mojang.logging.LogUtils.getLogger().warn(
                                "Pigmee client HTTP enabled, but no token was found in PIGMEE_CLIENT_HTTP_TOKEN or {}. Put a single 32+ character secret token in that file and rejoin.",
                                settings.tokenPath() == null ? "<unset>" : settings.tokenPath().toAbsolutePath());
                    } else if (mc.player != null) {
                        UUID currentTransport = transportId;
                        events = new com.moakiee.pigmeecraft.workstation.PigmeeEventStream();
                        endpoint = new PigmeeHttpEndpoint(settings.port(), Map.of(token, mc.player.getUUID()), (owner, request) -> submit(request, currentTransport), events);
                        var connected = new JsonObject();
                        connected.addProperty("state", "connected");
                        connected.addProperty("transport_id", currentTransport.toString());
                        connected.addProperty("dimension", mc.level.dimension().location().toString());
                        events.publish("connection", mc.player.getUUID(), null, connected);
                        com.mojang.logging.LogUtils.getLogger().info("Pigmee client HTTP listening on loopback port {}", endpoint.port());
                    }
                } catch (Exception failure) {
                    if (events != null) { events.close(); events = null; }
                    com.mojang.logging.LogUtils.getLogger().error("Pigmee client HTTP could not start ({})", failure.getClass().getSimpleName());
                }
            }
        }
        long now = System.nanoTime();
        for (var entry : java.util.List.copyOf(pending.entrySet())) if (entry.getValue().deadline < now || entry.getValue().future.isDone()) {
            pending.remove(entry.getKey()); entry.getValue().future.complete(result("RESPONSE_UNKNOWN"));
        }
    }
    private static CompletableFuture<JsonObject> submit(JsonObject request, UUID expectedTransport) {
        var future = new CompletableFuture<JsonObject>(); var copy = request.deepCopy();
        Minecraft.getInstance().execute(() -> {
            var mc = Minecraft.getInstance();
            if (!expectedTransport.equals(transportId) || endpoint == null || connection == null || connection != mc.getConnection() || mc.player == null) { future.complete(result("SOURCE_DISCONNECTED")); return; }
            if (copy.toString().length() > 8192) { future.complete(result("REQUEST_TOO_LARGE")); return; }
            String operation = copy.has("operation") && copy.get("operation").isJsonPrimitive() ? copy.get("operation").getAsString() : "";
            if (operation.equals("pigmee.ui_inspect") || operation.equals("pigmee.ui_action")) {
                PigmeeClientUi.execute(copy, transportId).whenComplete((response, failure) -> future.complete(!expectedTransport.equals(transportId)
                        ? result("SOURCE_DISCONNECTED") : failure == null ? response : result("RESPONSE_UNKNOWN"))); return;
            }
            if (pending.size() >= 32) { future.complete(result("QUEUE_FULL")); return; }
            UUID id = UUID.randomUUID(); pending.put(id, new Pending(connection, future, System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(5)));
            PigmeeNetwork.sendToServer(new PigmeeCommandPacket(id, copy.toString()));
        });
        return future;
    }
    public static void receive(PigmeeCommandReplyPacket packet) {
        var request = pending.remove(packet.correlation());
        if (request != null && request.connection == Minecraft.getInstance().getConnection()) {
            try { request.future.complete(PigmeeHttpEndpoint.parse(packet.json())); }
            catch (RuntimeException invalid) { request.future.complete(result("INVALID_RESPONSE")); }
        }
    }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); connection = null; }
    private static void clear() {
        transportId = UUID.randomUUID();
        PigmeeClientUi.clear();
        if (endpoint != null) endpoint.close(); endpoint = null;
        if (events != null) events.close(); events = null;
        attempted = false;
        for (var request : pending.values()) request.future.complete(result("SOURCE_DISCONNECTED")); pending.clear();
    }
}
