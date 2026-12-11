package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.network.PigmeeNetwork;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.ForgeEventFactory;

/** Bounded, same-dimension supplement to the real body's native chunk subscription. */
public final class PigmeeRemoteView {
    public static final int RADIUS = 2;
    public static final double MAX_DISTANCE = 1024;
    private final PigmeeControlLeases.Lease lease;
    private final net.minecraft.server.level.ServerLevel level;
    private final Set<Long> queued = new HashSet<>();
    private ChunkPos center;
    private boolean closed;

    PigmeeRemoteView(PigmeeControlLeases.Lease lease) { this.lease = lease; this.level = lease.actor.serverLevel(); }

    public static boolean enabled() {
        return com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.remoteViewEnabled();
    }

    static boolean allowed(ServerPlayer owner, PigmeeServerPlayer actor) {
        return enabled() && owner.level() == actor.level() && owner.distanceToSqr(actor) <= MAX_DISTANCE * MAX_DISTANCE;
    }

    static boolean insideNativeView(ServerPlayer player, ChunkPos pos) {
        var center = player.chunkPosition();
        int radius = player.server.getPlayerList().getViewDistance() + 1;
        return Math.abs(center.x - pos.x) <= radius && Math.abs(center.z - pos.z) <= radius;
    }

    boolean valid() {
        return !closed && lease.controller.serverLevel() == level && lease.actor.serverLevel() == level
                && lease.controller.isAlive() && !lease.controller.isRemoved() && lease.actor.isAlive() && !lease.actor.isRemoved()
                && allowed(lease.controller, lease.actor);
    }

    void tick() {
        if (closed) return;
        var owner = lease.controller; var level = lease.actor.serverLevel();
        var next = lease.actor.chunkPosition();
        if (!next.equals(center)) {
            for (long key : Set.copyOf(queued)) {
                var pos = new ChunkPos(key);
                if (!inside(next, pos.x, pos.z)) {
                    queued.remove(key);
                    drop(pos);
                    if (closed || !valid()) return;
                }
            }
            center = next;
            PigmeeNetwork.sendToPlayer(owner, new PigmeeRemoteViewPacket(lease.token, true, center.x, center.z));
        }
        int budget = 2;
        // Native player tickets belong to the actor; this view never adds loading tickets.
        // Ready-only access avoids synchronous remote terrain generation on use.
        for (int ring = 0; ring <= RADIUS && budget > 0; ring++) {
            for (int dx = -ring; dx <= ring && budget > 0; dx++) for (int dz = -ring; dz <= ring && budget > 0; dz++) {
                if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                long key = ChunkPos.asLong(center.x + dx, center.z + dz);
                if (queued.contains(key)) continue;
                var pos = new ChunkPos(key);
                // A native subscription already owns its send and watch event.
                if (insideNativeView(owner, pos)) { queued.add(key); continue; }
                var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
                if (chunk == null) continue;
                queued.add(key);
                owner.trackChunk(pos, new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
                ForgeEventFactory.fireChunkWatch(owner, chunk, level);
                if (closed) return;
                budget--;
            }
        }
        // Refresh stationary entities after initial chunk send, while preserving the body's
        // ordinary native tracking. No camera/position/PlayerList substitution occurs.
        if (owner.server.getTickCount() % 10 == 0 || (!lease.ready() && tracks(center.x, center.z))) level.getChunkSource().chunkMap.move(owner);
    }

    private static boolean inside(ChunkPos center, int x, int z) {
        return Math.abs(x - center.x) <= RADIUS && Math.abs(z - center.z) <= RADIUS;
    }

    boolean tracks(int x, int z) {
        long key = ChunkPos.asLong(x, z);
        return valid() && queued.contains(key);
    }

    public int chunkCount() { return queued.size(); }

    private void drop(ChunkPos pos) {
        var owner = lease.controller;
        if (owner.serverLevel() != level || !insideNativeView(owner, pos)) {
            ForgeEventFactory.fireChunkUnWatch(owner, pos, level);
            if (owner.serverLevel() == level) {
                if (insideNativeView(owner, pos)) installNative(pos);
                else owner.untrackChunk(pos);
            }
        }
    }

    private void installNative(ChunkPos pos) {
        var owner = lease.controller;
        if (owner.serverLevel() != level) return;
        var chunk = level.getChunkSource().getChunkNow(pos.x, pos.z);
        if (chunk != null) owner.trackChunk(pos, new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null));
    }

    void close() {
        if (closed) return;
        closed = true;
        var owner = lease.controller;
        var previous = Set.copyOf(queued);
        queued.clear();
        if (owner.serverLevel() != level) {
            return;
        }
        for (long key : previous) {
            var pos = new ChunkPos(key);
            if (insideNativeView(owner, pos)) {
                installNative(pos);
            } else drop(pos);
        }
        owner.serverLevel().getChunkSource().chunkMap.move(owner);
        PigmeeNetwork.sendToPlayer(owner, new PigmeeRemoteViewPacket(lease.token, false, 0, 0));
    }

    public static boolean watches(ServerPlayer viewer, int x, int z) {
        var view = current(viewer);
        return view != null && view.tracks(x, z);
    }

    public static boolean retains(ServerPlayer viewer, int x, int z) {
        var view = current(viewer);
        return view != null && view.valid() && view.queued.contains(ChunkPos.asLong(x, z));
    }

    public static Vec3 trackingPosition(ServerPlayer viewer, Entity target, Vec3 original) {
        var view = current(viewer);
        return view != null && view.tracks(target.chunkPosition().x, target.chunkPosition().z)
                ? view.lease.actor.position() : original;
    }

    private static PigmeeRemoteView current(ServerPlayer viewer) {
        var manager = PigmeeWorkstationRuntime.existingManager(viewer.server);
        return manager == null ? null : manager.controls().remoteView(viewer);
    }
}
