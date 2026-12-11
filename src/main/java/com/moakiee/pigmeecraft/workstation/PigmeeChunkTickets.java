package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.PigmeeCraft;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.world.chunk.RegisterTicketControllersEvent;
import net.neoforged.neoforge.common.world.chunk.TicketController;
import net.neoforged.neoforge.common.world.chunk.TicketHelper;

/** Temporary UUID-owned ticking tickets used while restoring an actor before native player tracking takes over. */
public final class PigmeeChunkTickets {
    public static final ResourceLocation CONTROLLER_ID = PigmeeCraft.id("workstation_startup");
    static final int STARTUP_TIMEOUT_TICKS = 200;
    static final TicketController CONTROLLER = new TicketController(CONTROLLER_ID, PigmeeChunkTickets::validateTickets);

    private record Entry(ResourceKey<Level> dimension, long chunk, int acquiredTick) {}

    private static final Map<MinecraftServer, Map<UUID, Set<Entry>>> ACTIVE = new IdentityHashMap<>();

    private PigmeeChunkTickets() {}

    public static void register(RegisterTicketControllersEvent event) {
        event.register(CONTROLLER);
    }

    static ChunkPos savedChunk(PigmeeActorStore.Record record) {
        var pos = record.playerData.getList("Pos", Tag.TAG_DOUBLE);
        return new ChunkPos(Mth.floor(pos.getDouble(0)) >> 4, Mth.floor(pos.getDouble(2)) >> 4);
    }

    static boolean acquire(ServerLevel level, UUID actorId, ChunkPos chunk) {
        var server = level.getServer();
        boolean added = CONTROLLER.forceChunk(level, actorId, chunk.x, chunk.z, true, true);
        ACTIVE.computeIfAbsent(server, ignored -> new HashMap<>())
                .computeIfAbsent(actorId, ignored -> new HashSet<>())
                .add(new Entry(level.dimension(), chunk.toLong(), server.getTickCount()));
        return added;
    }

    static boolean release(ServerLevel level, UUID actorId, ChunkPos chunk) {
        var server = level.getServer();
        boolean removed = CONTROLLER.forceChunk(level, actorId, chunk.x, chunk.z, false, true);
        var byActor = ACTIVE.get(server);
        if (byActor != null) {
            var entries = byActor.get(actorId);
            if (entries != null) {
                entries.removeIf(entry -> entry.dimension.equals(level.dimension()) && entry.chunk == chunk.toLong());
                if (entries.isEmpty()) byActor.remove(actorId);
            }
            if (byActor.isEmpty()) ACTIVE.remove(server);
        }
        return removed;
    }

    static void releaseAll(MinecraftServer server, UUID actorId) {
        var byActor = ACTIVE.get(server);
        if (byActor == null) return;
        var entries = byActor.remove(actorId);
        if (byActor.isEmpty()) ACTIVE.remove(server);
        if (entries == null) return;
        for (var entry : entries) {
            var level = server.getLevel(entry.dimension);
            if (level != null) {
                CONTROLLER.forceChunk(level, actorId, ChunkPos.getX(entry.chunk), ChunkPos.getZ(entry.chunk), false, true);
            }
        }
    }

    static void releaseStaleAfterRestore(MinecraftServer server, PigmeeActorStore store) {
        var byActor = ACTIVE.get(server);
        if (byActor == null) return;
        for (var actorId : new ArrayList<>(byActor.keySet())) {
            var record = store.records.get(actorId);
            if (record == null || record.state != PigmeeActorStore.State.ACTIVE || store.live.containsKey(actorId)) {
                releaseAll(server, actorId);
            }
        }
    }

    static void tick(MinecraftServer server, PigmeeActorStore store) {
        var byActor = ACTIVE.get(server);
        if (byActor == null) return;
        int now = server.getTickCount();
        for (var actorId : new ArrayList<>(byActor.keySet())) {
            var entries = byActor.get(actorId);
            if (entries == null) continue;
            var record = store.records.get(actorId);
            boolean live = store.live.containsKey(actorId);
            boolean invalidRecord = record == null || record.state == PigmeeActorStore.State.DEAD
                    || record.state == PigmeeActorStore.State.CARRIED || record.state == PigmeeActorStore.State.QUARANTINED;
            for (var entry : new ArrayList<>(entries)) {
                if (live || invalidRecord || now - entry.acquiredTick >= STARTUP_TIMEOUT_TICKS) {
                    var level = server.getLevel(entry.dimension);
                    if (level != null) {
                        release(level, actorId, new ChunkPos(entry.chunk));
                    } else {
                        entries.remove(entry);
                    }
                }
            }
            if (entries.isEmpty()) byActor.remove(actorId);
        }
        if (byActor.isEmpty()) ACTIVE.remove(server);
    }

    static void clearServer(MinecraftServer server) {
        var byActor = ACTIVE.remove(server);
        if (byActor == null) return;
        for (var entry : byActor.entrySet()) {
            UUID actorId = entry.getKey();
            for (var ticket : entry.getValue()) {
                var level = server.getLevel(ticket.dimension);
                if (level != null) {
                    CONTROLLER.forceChunk(level, actorId, ChunkPos.getX(ticket.chunk), ChunkPos.getZ(ticket.chunk), false, true);
                }
            }
        }
    }

    static int trackedCount(MinecraftServer server, UUID actorId) {
        var byActor = ACTIVE.get(server);
        if (byActor == null) return 0;
        var entries = byActor.get(actorId);
        return entries == null ? 0 : entries.size();
    }

    static int trackedTotal(MinecraftServer server) {
        var byActor = ACTIVE.get(server);
        if (byActor == null) return 0;
        return byActor.values().stream().mapToInt(Set::size).sum();
    }

    private static void validateTickets(ServerLevel level, TicketHelper helper) {
        var server = level.getServer();
        var overworld = server.overworld();
        PigmeeActorStore store = overworld == null ? null
                : overworld.getDataStorage().get(PigmeeActorStore.FACTORY, PigmeeActorStore.KEY);
        validate(level, helper, store);
    }

    static void validate(ServerLevel level, TicketHelper helper, PigmeeActorStore store) {
        String dimension = level.dimension().location().toString();
        var server = level.getServer();
        for (var blockOwner : helper.getBlockTickets().keySet()) {
            helper.removeAllTickets(blockOwner);
        }
        for (var entry : helper.getEntityTickets().entrySet()) {
            UUID actorId = entry.getKey();
            var ticketSet = entry.getValue();
            if (store == null || !store.writable()) {
                helper.removeAllTickets(actorId);
                continue;
            }
            var record = store.records.get(actorId);
            if (record == null
                    || (record.state != PigmeeActorStore.State.ACTIVE && record.state != PigmeeActorStore.State.DORMANT)
                    || !dimension.equals(record.playerData.getString("Dimension"))) {
                helper.removeAllTickets(actorId);
                continue;
            }
            long expected = savedChunk(record).toLong();
            for (long chunk : ticketSet.nonTicking()) {
                helper.removeTicket(actorId, chunk, false);
            }
            boolean kept = false;
            for (long chunk : ticketSet.ticking()) {
                if (chunk == expected) {
                    kept = true;
                } else {
                    helper.removeTicket(actorId, chunk, true);
                }
            }
            if (kept) {
                ACTIVE.computeIfAbsent(server, ignored -> new HashMap<>())
                        .computeIfAbsent(actorId, ignored -> new HashSet<>())
                        .add(new Entry(level.dimension(), expected, server.getTickCount()));
            }
        }
    }
}
