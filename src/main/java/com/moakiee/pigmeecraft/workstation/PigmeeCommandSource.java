package com.moakiee.pigmeecraft.workstation;

import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Authenticated transport identity and immutable authority; never constructed from command JSON. */
public record PigmeeCommandSource(UUID owner, UUID controller, String path, Set<UUID> actors,
        Set<String> operations, boolean allowOffline, BooleanSupplier connected) {
    private static final java.util.Map<Object, UUID> CLIENT_CONTROLLERS = new java.util.WeakHashMap<>();
    public PigmeeCommandSource {
        if (owner == null || controller == null || !Set.of("internal", "server", "client").contains(path) || connected == null
                || actors.size() > 256 || operations.size() > 128) throw new IllegalArgumentException("command authority");
        actors = Set.copyOf(actors); operations = Set.copyOf(operations);
    }
    static PigmeeCommandSource internal(UUID owner) { return new PigmeeCommandSource(owner, owner, "internal", Set.of(), Set.of(), true, () -> true); }
    static UUID clientController(Object connection) { synchronized (CLIENT_CONTROLLERS) { return CLIENT_CONTROLLERS.computeIfAbsent(connection, ignored -> UUID.randomUUID()); } }
    public boolean permits(UUID actor, String operation) { return (actor == null || actors.isEmpty() || actors.contains(actor)) && (operations.isEmpty() || operations.contains(operation)); }
    static UUID clientKey(UUID owner, UUID controller) {
        return UUID.nameUUIDFromBytes(("client:" + owner + ":" + controller).getBytes(StandardCharsets.UTF_8));
    }
    UUID windowKey() {
        if (path.equals("client")) return clientKey(owner, controller);
        return path.equals("internal") ? owner : UUID.nameUUIDFromBytes((owner + ":" + controller).getBytes(StandardCharsets.UTF_8));
    }
}
