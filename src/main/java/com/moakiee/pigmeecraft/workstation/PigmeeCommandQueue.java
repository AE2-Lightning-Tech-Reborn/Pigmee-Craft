package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;

/** IO threads enqueue immutable JSON copies; only the server tick touches the world. */
final class PigmeeCommandQueue {
    private record Pending(PigmeeCommandSource source, JsonObject request, CompletableFuture<JsonObject> future, java.util.function.BooleanSupplier valid) {}
    private final ConcurrentLinkedQueue<Pending> queue = new ConcurrentLinkedQueue<>();
    private final AtomicInteger size = new AtomicInteger();
    private final AtomicInteger peak = new AtomicInteger();
    int size() { return Math.min(32, size.get()); }
    int peak() { return peak.get(); }
    private volatile boolean closed;
    CompletableFuture<JsonObject> submit(UUID owner, JsonObject request) {
        return submit(owner, request, () -> true);
    }
    CompletableFuture<JsonObject> submit(UUID owner, JsonObject request, java.util.function.BooleanSupplier valid) {
        return submit(PigmeeCommandSource.internal(owner), request, valid);
    }
    CompletableFuture<JsonObject> submit(PigmeeCommandSource source, JsonObject request) { return submit(source, request, () -> true); }
    CompletableFuture<JsonObject> submit(PigmeeCommandSource source, JsonObject request, java.util.function.BooleanSupplier valid) {
        if (closed) return CompletableFuture.completedFuture(PigmeeCommandDispatcher.result("SERVER_STOPPED"));
        int reservation = size.incrementAndGet();
        if (reservation > 32) { size.decrementAndGet(); return CompletableFuture.completedFuture(PigmeeCommandDispatcher.result("QUEUE_FULL")); }
        peak.accumulateAndGet(reservation, Math::max);
        var future = new CompletableFuture<JsonObject>(); var pending = new Pending(source, request.deepCopy(), future, valid); queue.add(pending);
        if (closed && queue.remove(pending)) { size.decrementAndGet(); future.complete(PigmeeCommandDispatcher.result("SERVER_STOPPED")); }
        return future;
    }
    void drain(PigmeeCommandDispatcher dispatcher) {
        for (int i = 0; i < 8; i++) {
            var pending = queue.poll(); if (pending == null) break; size.decrementAndGet();
            if (!pending.future.isDone()) pending.future.complete(pending.valid.getAsBoolean() ? dispatcher.execute(pending.source, pending.request) : PigmeeCommandDispatcher.result("SOURCE_DISCONNECTED"));
        }
    }
    void close() {
        closed = true; Pending pending;
        while ((pending = queue.poll()) != null) { size.decrementAndGet(); pending.future.complete(PigmeeCommandDispatcher.result("SERVER_STOPPED")); }
    }
}
