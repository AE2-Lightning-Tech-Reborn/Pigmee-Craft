package com.moakiee.pigmeecraft.workstation;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.UUID;

final class PigmeeServerHttpGateway implements AutoCloseable {
    private final PigmeeCommandQueue queue;
    private final PigmeeHttpEndpoint endpoint;
    int port() { return endpoint.port(); }
    private PigmeeServerHttpGateway(int port, java.util.Map<String, UUID> credentials, PigmeeCommandQueue queue) throws java.io.IOException { this.queue = queue; endpoint = new PigmeeHttpEndpoint(port, credentials, queue::submit); }
    static PigmeeServerHttpGateway start(PigmeeCommandQueue queue) {
        if (!Boolean.getBoolean("pigmeecraft.pigmeeServerHttp")) return null;
        try {
            String filename = System.getenv("PIGMEE_HTTP_CREDENTIALS");
            if (filename == null) throw new IllegalArgumentException("PIGMEE_HTTP_CREDENTIALS is required");
            var path = Path.of(filename); if (Files.size(path) > 32_768) throw new IllegalArgumentException("Credential file size");
            var entries = PigmeeHttpEndpoint.parse(Files.readString(path)).getAsJsonArray("owners");
            if (entries == null || entries.isEmpty() || entries.size() > 64) throw new IllegalArgumentException("Credential owner list");
            var credentials = new HashMap<String, UUID>();
            for (var entry : entries) {
                var object = entry.getAsJsonObject(); var token = PigmeeCommandDispatcher.text(object, "token");
                if (credentials.put(token, UUID.fromString(PigmeeCommandDispatcher.text(object, "owner_id"))) != null) throw new IllegalArgumentException("Duplicate credential");
            }
            var gateway = new PigmeeServerHttpGateway(Integer.getInteger("pigmeecraft.pigmeeServerHttpPort", 8765), credentials, queue);
            com.mojang.logging.LogUtils.getLogger().info("Pigmee server HTTP listening on loopback port {}", gateway.endpoint.port()); return gateway;
        } catch (Exception failure) { com.mojang.logging.LogUtils.getLogger().error("Pigmee server HTTP could not start ({})", failure.getClass().getSimpleName()); return null; }
    }
    @Override public void close() { queue.close(); endpoint.close(); }
}
