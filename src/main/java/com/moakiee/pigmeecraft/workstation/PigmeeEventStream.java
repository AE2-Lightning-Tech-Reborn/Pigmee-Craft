package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.ArrayDeque;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

/** Bounded, principal-scoped SSE event stream with monotonic IDs and replay window. */
public final class PigmeeEventStream implements AutoCloseable {
    public static final int RETENTION_WINDOW = 256;
    public static final int MAX_SUBSCRIBERS = 8;
    private static final int SUBSCRIBER_QUEUE_CAPACITY = 64;

    public record Event(long id, String type, UUID owner, UUID actor, JsonObject payload) {}

    private static final Event CLOSED_SENTINEL = new Event(-1, "closed", null, null, new JsonObject());

    private final Object lock = new Object();
    private final ArrayDeque<Event> history = new ArrayDeque<>(RETENTION_WINDOW);
    private final Set<Subscription> subscribers = ConcurrentHashMap.newKeySet();
    private final java.util.Map<UUID, java.util.function.Consumer<JsonObject>> clientRelays = new ConcurrentHashMap<>();
    private volatile String worldId;
    private long sequence;
    private long evictedUpTo;
    private volatile boolean closed;

    public static final class Subscription implements AutoCloseable {
        private final PigmeeEventStream stream;
        private final PigmeeCommandSource source;
        private final LinkedBlockingQueue<Event> queue = new LinkedBlockingQueue<>(SUBSCRIBER_QUEUE_CAPACITY);
        private volatile boolean closed;

        private Subscription(PigmeeEventStream stream, PigmeeCommandSource source) {
            this.stream = stream;
            this.source = source;
        }

        boolean matches(UUID owner, UUID actor) {
            if (!source.connected().getAsBoolean()) return false;
            if (owner != null && !source.owner().equals(owner)) return false;
            return actor == null || source.permits(actor, "pigmee.status");
        }

        void offer(Event event) {
            if (closed) return;
            if (!queue.offer(event)) {
                queue.clear();
                var resync = new JsonObject();
                resync.addProperty("status", "RESYNC_REQUIRED");
                resync.addProperty("reason", "subscriber_queue_overflow");
                resync.addProperty("latest_event_id", stream.latestId());
                queue.offer(new Event(event.id(), "resync_required", source.owner(), null, resync));
            }
        }

        void signalClosed() {
            closed = true;
            queue.clear();
            queue.offer(CLOSED_SENTINEL);
        }

        public Event poll(long timeout, TimeUnit unit) throws InterruptedException {
            if (closed && queue.isEmpty()) return null;
            var event = queue.poll(timeout, unit);
            return event == CLOSED_SENTINEL ? null : event;
        }

        public boolean isClosed() {
            return closed || stream.closed || !source.connected().getAsBoolean();
        }

        @Override
        public void close() {
            closed = true;
            stream.subscribers.remove(this);
            queue.clear();
            queue.offer(CLOSED_SENTINEL);
        }
    }

    public void bindWorld(String id) { worldId = id; }
    boolean matchesWorld(String id) { return id.equals(worldId); }

    void relayTo(UUID owner, java.util.function.Consumer<JsonObject> send) {
        clientRelays.put(owner, send);
    }

    void removeRelay(UUID owner) { clientRelays.remove(owner); }

    public long latestId() {
        synchronized (lock) {
            return sequence;
        }
    }

    public Event publish(String type, UUID owner, UUID actor, JsonObject data) {
        if (closed || type == null || type.isEmpty() || data == null) return null;
        var copy = data.deepCopy();
        Event event;
        synchronized (lock) {
            if (closed) return null;
            long id = ++sequence;
            copy.addProperty("event_sequence", id);
            copy.addProperty("type", type);
            copy.addProperty("timestamp_ms", System.currentTimeMillis());
            event = new Event(id, type, owner, actor, copy);
            if (history.size() >= RETENTION_WINDOW) {
                var evicted = history.removeFirst();
                evictedUpTo = evicted.id();
            }
            history.addLast(event);
            for (var subscriber : subscribers) {
                if (subscriber.matches(owner, actor)) subscriber.offer(event);
            }
        }
        var relay = owner == null ? null : clientRelays.get(owner);
        if (relay != null) {
            try {
                relay.accept(copy.deepCopy());
            } catch (RuntimeException disconnected) {
                clientRelays.remove(owner, relay);
            }
        }
        return event;
    }

    public Subscription subscribe(PigmeeCommandSource source, Long lastEventId) {
        if (closed || source == null || !source.connected().getAsBoolean()) return null;
        synchronized (lock) {
            if (closed || subscribers.size() >= MAX_SUBSCRIBERS) return null;
            var subscription = new Subscription(this, source);
            if (lastEventId != null) {
                if (lastEventId < 0 || lastEventId > sequence || (evictedUpTo > 0 && lastEventId < evictedUpTo)) {
                    var resync = new JsonObject();
                    resync.addProperty("status", "RESYNC_REQUIRED");
                    resync.addProperty("requested_last_event_id", lastEventId);
                    resync.addProperty("earliest_event_id", history.isEmpty() ? sequence : history.peekFirst().id());
                    resync.addProperty("latest_event_id", sequence);
                    subscription.offer(new Event(sequence, "resync_required", source.owner(), null, resync));
                } else {
                    for (var past : history) {
                        if (past.id() > lastEventId && subscription.matches(past.owner(), past.actor())) {
                            subscription.offer(past);
                        }
                    }
                }
            }
            subscribers.add(subscription);
            return subscription;
        }
    }

    public int subscriberCount() {
        return subscribers.size();
    }

    @Override
    public void close() {
        synchronized (lock) {
            closed = true;
            for (var subscriber : subscribers) {
                subscriber.signalClosed();
            }
            subscribers.clear();
            clientRelays.clear();
        }
    }
}
