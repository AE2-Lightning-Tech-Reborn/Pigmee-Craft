package com.moakiee.pigmeecraft.workstation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.UUID;

final class PigmeeServerHttpGateway implements AutoCloseable {
    private final PigmeeCommandQueue queue;
    private final PigmeeHttpEndpoint endpoint;
    int port() { return endpoint.port(); }
    private PigmeeServerHttpGateway(int port, java.util.Map<String, PigmeeCommandSource> credentials, PigmeeCommandQueue queue, PigmeeEventStream events) throws java.io.IOException { this.queue = queue; endpoint = PigmeeHttpEndpoint.scoped(port, credentials, queue::submit, events); }
    static PigmeeServerHttpGateway start(PigmeeCommandQueue queue, PigmeeEventStream events) {
        try {
            var settings = PigmeeGatewaySettings.server();
            if (!settings.enabled()) return null;
            var path = settings.credentialsPath();
            if (path == null) throw new IllegalArgumentException("Server HTTP credentials path is required");
            if (!Files.isRegularFile(path)) {
                com.mojang.logging.LogUtils.getLogger().warn(
                        "Pigmee server HTTP enabled, but credentials file was not found at {}. Create a JSON file with {\"owners\":[{\"owner_id\":\"<player-uuid>\",\"token\":\"<32+ char secret>\"}]} and restart.",
                        path.toAbsolutePath());
                return null;
            }
            if (Files.size(path) > 32_768) throw new IllegalArgumentException("Credential file size");
            var entries = PigmeeHttpEndpoint.parse(Files.readString(path)).getAsJsonArray("owners");
            if (entries == null || entries.isEmpty() || entries.size() > 64) throw new IllegalArgumentException("Credential owner list");
            var credentials = new HashMap<String, PigmeeCommandSource>(); var controllers = new java.util.HashSet<UUID>();
            for (var entry : entries) {
                var object = entry.getAsJsonObject();
                var token = PigmeeGatewaySettings.validateToken(PigmeeCommandDispatcher.text(object, "token"));
                UUID owner = UUID.fromString(PigmeeCommandDispatcher.text(object, "owner_id"));
                UUID controller = object.has("controller_id") ? UUID.fromString(PigmeeCommandDispatcher.text(object, "controller_id"))
                        : UUID.nameUUIDFromBytes(("pigmee-server:" + owner + ":" + token).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                if (!controllers.add(controller)) throw new IllegalArgumentException("Duplicate controller");
                var actors = new java.util.HashSet<UUID>(); if (object.has("actor_ids")) { var ids = object.getAsJsonArray("actor_ids"); if (ids.isEmpty()) throw new IllegalArgumentException("Empty actor scope"); for (var id : ids) actors.add(UUID.fromString(id.getAsString())); }
                var operations = new java.util.HashSet<String>(); if (object.has("operations")) { var names = object.getAsJsonArray("operations"); if (names.isEmpty()) throw new IllegalArgumentException("Empty operation scope"); for (var name : names) operations.add(name.getAsString()); }
                var source = new PigmeeCommandSource(owner, controller, "server", actors, operations, PigmeeTargetActions.bool(object, "allow_offline", false), () -> true);
                if (credentials.put(token, source) != null) throw new IllegalArgumentException("Duplicate credential");
            }
            var gateway = new PigmeeServerHttpGateway(settings.port(), credentials, queue, events);
            com.mojang.logging.LogUtils.getLogger().info("Pigmee server HTTP listening on loopback port {}", gateway.endpoint.port()); return gateway;
        } catch (Exception failure) {
            com.mojang.logging.LogUtils.getLogger().error(
                    "Pigmee server HTTP disabled ({}). Check workstation.api port and credentials file.",
                    failure.getClass().getSimpleName());
            return null;
        }
    }
    @Override public void close() { queue.close(); endpoint.close(); }
}
