package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.network.PigmeeNetwork;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.Vec3;

/** Server-thread lifecycle. Does not call PlayerList.placeNewPlayer/remove/save. */
public final class PigmeeActorManager {
    private final MinecraftServer server;
    private final PigmeeControlLeases controls = new PigmeeControlLeases(this);
    private final PigmeeCreativeCatalog creativeCatalog = new PigmeeCreativeCatalog();
    private final PigmeeCommandDispatcher commands;
    private final PigmeeCommandQueue commandQueue = new PigmeeCommandQueue();
    private final PigmeeEventStream events = new PigmeeEventStream();
    private final String worldId;
    final PigmeePerformance performance = new PigmeePerformance();
    private PigmeeServerHttpGateway httpGateway;
    void startGateway() { if (httpGateway == null) httpGateway = PigmeeServerHttpGateway.start(commandQueue, events); }
    int httpPort() { return httpGateway == null ? -1 : httpGateway.port(); }
    PigmeeCommandQueue commandQueue() { return commandQueue; }
    public PigmeeEventStream events() { return events; }
    public String worldId() { return worldId; }
    public PigmeeCommandDispatcher commands() { return commands; }
    MinecraftServer server() { return server; }
    PigmeeCreativeCatalog creativeCatalog() { return creativeCatalog; }
    public PigmeeControlLeases controls() { return controls; }
    final PigmeeActorStore store;
    private final Path savePath;
    private final Path runningMarker;
    private boolean markedRunning;
    private CompoundTag cleanSnapshot;
    private boolean stopping;
    private final java.util.Set<UUID> activating = new java.util.HashSet<>();
    private final java.util.Set<UUID> detaching = new java.util.HashSet<>();
    private final java.util.Set<UUID> recoveringOwners = new java.util.HashSet<>();
    private final Map<UUID, Integer> preparingOwners = new java.util.HashMap<>();
    boolean drainingShutdown;
    boolean reportedShutdownYield;

    PigmeeActorManager(MinecraftServer server) {
        this.server = server;
        Path root = server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize();
        worldId = UUID.nameUUIDFromBytes(("pigmee-world:" + root + ":" + server.overworld().getSeed())
                .getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();
        commands = new PigmeeCommandDispatcher(server, this);
        Path data = server.getWorldPath(LevelResource.ROOT).resolve("data");
        savePath = data.resolve(PigmeeActorStore.KEY + ".dat");
        runningMarker = data.resolve(PigmeeActorStore.KEY + ".running");
        var storage = server.overworld().getDataStorage();
        var loaded = storage.get(PigmeeActorStore::load, PigmeeActorStore.KEY);
        if (loaded == null && Files.exists(savePath)) {
            throw new IllegalStateException("Unreadable Pigmee save; refusing to overwrite " + savePath);
        }
        store = loaded == null ? new PigmeeActorStore() : loaded;
        if (loaded == null) storage.set(PigmeeActorStore.KEY, store);
        if (Files.exists(runningMarker)) {
            // Includes dormant records: one could have been activated since the last disk save.
            for (var record : store.records.values()) {
                if (record.state != PigmeeActorStore.State.DEAD) {
                    record.state = PigmeeActorStore.State.QUARANTINED;
                    record.diagnostic = "Previous process did not complete a verified clean save";
                }
            }
            store.setDirty();
        }
    }

    private void checkThread() {
        if (!server.isSameThread()) throw new IllegalStateException("Pigmee lifecycle requires the server thread");
        if (!store.writable()) throw new IllegalStateException("Pigmee save quarantined: unsupported or corrupt data");
    }

    void checkAdmission() {
        checkThread();
        if (stopping || !server.isRunning()) throw new IllegalStateException("Workstation admission unavailable while server stops");
    }

    public PigmeeServerPlayer create(UUID owner, ServerLevel level, Vec3 pos, float yaw) {
        return activate(prepare(owner, level, pos, yaw, PigmeeVariant.NORMAL).id);
    }

    PigmeeActorStore.Record prepare(UUID owner, ServerLevel level, Vec3 pos, float yaw, PigmeeVariant variant) {
        checkAdmission();
        if (owner == null || level == null || level.getServer() != server || variant == null || pos == null
                || !Double.isFinite(pos.x) || !Double.isFinite(pos.y) || !Double.isFinite(pos.z) || !Float.isFinite(yaw)
                || Math.abs(pos.x) > 30_000_000 || Math.abs(pos.z) > 30_000_000 || Math.abs(pos.y) > 20_000_000) throw new IllegalArgumentException("Invalid workstation owner, level or pose");
        if (store.records.size() + preparingOwners.values().stream().mapToInt(Integer::intValue).sum() >= PigmeeActorStore.MAX_RECORDS) throw new IllegalStateException("Workstation save identity limit reached");
        if (store.records.values().stream().filter(record -> record.owner.equals(owner) && record.state != PigmeeActorStore.State.DEAD
                && !confirmedControllerRollback(record)).count()
                + preparingOwners.getOrDefault(owner, 0)
                >= PigmeeCommonConfig.maxOwnedWorkstationActors()) throw new PigmeeWorkstationFailure("owned_limit", "Owner workstation identity limit reached");
        checkActiveCapacity();
        UUID id;
        do { id = UUID.randomUUID(); } while (id.equals(owner) || store.records.containsKey(id));
        preparingOwners.merge(owner, 1, Integer::sum);
        PigmeeServerPlayer actor = null;
        try {
            markRunning();
            actor = new PigmeeServerPlayer(level, id, owner, variant);
            actor.moveTo(pos.x, pos.y, pos.z, yaw, 0);
            actor.setGameMode(variant.gameType());
            if (actor.gameMode.getGameModeForPlayer() != variant.gameType()) throw new IllegalStateException("Game mode change denied by native hook");
            var record = new PigmeeActorStore.Record(id, owner, variant, PigmeeActorStore.State.DORMANT, actor.saveWithoutId(new CompoundTag()));
            var principal = server.getPlayerList().getPlayer(owner);
            record.ownerName = principal == null ? owner.toString() : principal.getGameProfile().getName();
            store.records.put(id, record); store.setDirty();
            return record;
        } finally {
            try { if (actor != null) { actor.getAdvancements().stopListening(); actor.getTextFilter().leave(); } }
            finally { preparingOwners.compute(owner, (key, count) -> count == 1 ? null : count - 1); }
        }
    }

    public PigmeeServerPlayer activate(UUID id) {
        return activate(id, false, null);
    }

    PigmeeServerPlayer activateControllerConversion(UUID id) {
        return activate(id, true, null);
    }

    private PigmeeServerPlayer activate(UUID id, boolean controllerConversion, PigmeeCarrierItem.Deployment deployment) {
        checkAdmission();
        if (detaching.contains(id)) throw new IllegalStateException("Workstation is completing body removal");
        var record = require(id);
        if (!controllerConversion && controllerPending(record)) throw new IllegalStateException("Controller activation has not committed; inspect the conversion record");
        markRunning();
        PigmeeServerPlayer existing = store.live.get(id);
        if (existing != null) return existing;
        if (activating.contains(id)) throw new IllegalStateException("Workstation activation already in progress");
        if (record.state == PigmeeActorStore.State.DEAD || record.state == PigmeeActorStore.State.QUARANTINED) {
            throw new IllegalStateException("Cannot activate " + record.state + ": " + record.diagnostic);
        }
        if (record.state == PigmeeActorStore.State.CARRIED && deployment == null) {
            throw new PigmeeWorkstationFailure("carried", "Deploy this Pigmee from its carrier");
        }
        checkActiveCapacity();
        activating.add(id);
        try {
            for (ServerLevel world : server.getAllLevels()) {
                if (world.getEntity(id) != null) throw new IllegalStateException("UUID already exists in world");
            }
            if (server.getPlayerList().getPlayer(id) != null) throw new IllegalStateException("UUID in login list");
            ServerLevel level = deployment == null ? server.getLevel(ResourceKey.create(Registries.DIMENSION,
                    new ResourceLocation(record.playerData.getString("Dimension")))) : deployment.level();
            if (level == null) throw new PigmeeWorkstationFailure("dimension", "Saved dimension unavailable");
            if (deployment != null) deployment.verify(null);
            if (record.origin != null) {
                ServerLevel originLevel = server.getLevel(ResourceKey.create(Registries.DIMENSION,
                        new ResourceLocation(record.origin.getString("Dimension"))));
                if (originLevel == null || sourceRestored(originLevel, record.origin)) {
                    record.state = PigmeeActorStore.State.QUARANTINED;
                    record.diagnostic = "Activation source still present or dimension missing; inspect before recovery";
                    store.setDirty();
                    throw new IllegalStateException(record.diagnostic);
                }
            }
            var startupChunk = deployment == null
                    ? PigmeeChunkTickets.savedChunk(record)
                    : new net.minecraft.world.level.ChunkPos(BlockPos.containing(deployment.position()));
            PigmeeChunkTickets.acquire(level, id, startupChunk);
            PigmeeServerPlayer actor = null;
            boolean joinAttempted = false;
            boolean joinDenied = false;
            try {
                // Ensure the saved or deployment chunk is available and ticking before player admission.
                level.getChunk(startupChunk.x, startupChunk.z);
                actor = new PigmeeServerPlayer(level, id, record.owner, record.variant);
                actor.load(store.activationData(record));
                if (!actor.isAlive()) throw new IllegalStateException("Saved actor is dead");
                if (deployment != null) {
                    var position = deployment.position();
                    actor.moveTo(position.x, position.y, position.z, deployment.owner().getYRot(), 0);
                    actor.resetFallDistance();
                    actor.setPortalCooldown();
                }
                actor.setGameMode(record.variant.gameType());
                if (actor.gameMode.getGameModeForPlayer() != record.variant.gameType()) throw new IllegalStateException("Game mode change denied by native hook");
                PigmeePhaseFlight.tick(actor);
                actor.setDeltaMovement(Vec3.ZERO);
                actor.initInventoryMenu();
                if (deployment != null) deployment.verify(actor);
                sendProfile(actor);
                joinAttempted = true;
                level.addNewPlayer(actor); // Tracking installs native DistanceManager player tickets.
                joinDenied = level.getEntity(id) != actor;
                if (joinDenied) throw new IllegalStateException("EntityJoinLevelEvent denied actor");
                level.getChunkSource().move(actor);
                checkAdmission();
                if (deployment != null) {
                    if (!actor.isAlive() || actor.isRemoved() || !deployment.position().equals(actor.position())) {
                        throw new IllegalStateException("Pigmee changed during deployment");
                    }
                    deployment.verify(actor);
                }
            } catch (RuntimeException | Error failed) {
                boolean retry = deployment != null && failed instanceof IllegalStateException
                        && (!joinAttempted || joinDenied) && (actor == null || (actor.isAlive() && !actor.isRemoved()));
                if (actor != null) actor.detach();
                if (!retry) {
                    record.state = PigmeeActorStore.State.QUARANTINED;
                    record.diagnostic = "World admission failed: " + failed.getMessage();
                }
                store.setDirty();
                server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(id)));
                throw failed;
            } finally {
                // Native player tracking now owns loading; release the startup temporary ticket.
                PigmeeChunkTickets.release(level, id, startupChunk);
            }
            store.live.put(id, actor);
            record.state = PigmeeActorStore.State.ACTIVE;
            record.carrierToken = null;
            record.idleSince = server.overworld().getGameTime();
            store.cleanShutdown = false;
            store.setDirty();
            publishLoading(record, level.dimension().location().toString(), deployment != null);
            return actor;
        } finally { activating.remove(id); }
    }

    private void publishLoading(PigmeeActorStore.Record record, String dimension, boolean deployed) {
        var data = new com.google.gson.JsonObject();
        data.addProperty("actor_id", record.id.toString());
        data.addProperty("owner_id", record.owner.toString());
        data.addProperty("variant", record.variant.name());
        data.addProperty("state", record.state.name());
        if (dimension != null) data.addProperty("dimension", dimension);
        if (deployed) data.addProperty("deployed", true);
        if (!record.diagnostic.isEmpty()) data.addProperty("diagnostic", record.diagnostic);
        events.publish("loading", record.owner, record.id, data);
    }

    void pack(ServerPlayer owner, InteractionHand hand, PigmeeServerPlayer actor) {
        checkAdmission();
        var id = actor.getUUID();
        var level = actor.serverLevel();
        var stack = owner.getItemInHand(hand);
        if (!ownedBy(id, owner.getUUID()) || active(id) != actor || detaching.contains(id)
                || !actor.isAlive() || actor.isRemoved() || actor.isPassenger() || actor.isVehicle()
                || actor.processingAction() || actor.processingBodyTick() || actor.processingDeath()
                || !PigmeeCarrierItem.empty(stack) || !canPackAt(owner, actor, level)) {
            throw new PigmeeWorkstationFailure("pack", "Only the owner can pack a nearby, available Pigmee with an empty carrier");
        }
        deactivate(id);
        checkAdmission();
        var record = require(id);
        if (record.state != PigmeeActorStore.State.DORMANT || owner.getItemInHand(hand) != stack
                || !PigmeeCarrierItem.empty(stack) || !canPackAt(owner, actor, level)) {
            throw new IllegalStateException("Pigmee or held carrier changed during packing");
        }
        record.state = PigmeeActorStore.State.CARRIED;
        issueCarrier(record, owner, stack);
        publishLoading(record, level.dimension().location().toString(), false);
    }

    private static boolean canPackAt(ServerPlayer owner, PigmeeServerPlayer actor, ServerLevel level) {
        return PigmeeCarrierItem.validOwner(owner, level) && owner.canReach(actor, 0)
                && owner.mayInteract(level, actor.blockPosition());
    }

    void deploy(PigmeeCarrierItem.Deployment deployment) {
        checkAdmission();
        var claim = deployment.claim();
        var record = store.records.get(claim.actor());
        if (record == null || !record.owner.equals(deployment.owner().getUUID())
                || record.state != PigmeeActorStore.State.CARRIED || !claim.token().equals(record.carrierToken)) {
            throw new PigmeeWorkstationFailure("invalid_carrier", "Carrier is out of date or belongs to another owner");
        }
        activate(record.id, false, deployment);
        deployment.clear();
    }

    void reissueCarrier(ServerPlayer owner, UUID id) {
        checkAdmission();
        var record = require(id);
        var stack = owner.getMainHandItem();
        if (record.state != PigmeeActorStore.State.CARRIED || activating.contains(id)
                || !record.owner.equals(owner.getUUID()) || !PigmeeCarrierItem.validOwner(owner, owner.serverLevel())
                || !PigmeeCarrierItem.empty(stack)) {
            throw new IllegalStateException("The owner must hold an empty carrier for a stored Pigmee");
        }
        markRunning();
        issueCarrier(record, owner, stack);
    }

    private void issueCarrier(PigmeeActorStore.Record record, ServerPlayer owner, net.minecraft.world.item.ItemStack stack) {
        record.carrierToken = UUID.randomUUID();
        PigmeeCarrierItem.fill(stack, record.id, record.carrierToken);
        owner.getInventory().setChanged();
        store.setDirty();
    }

    private static boolean sourceRestored(ServerLevel level, CompoundTag origin) {
        var pos = BlockPos.of(origin.getLong("Pos"));
        if (PigmeeVariant.fromBlock(level.getBlockState(pos)) == null) return false;
        var saved = origin.getCompound("BlockEntity");
        String key = com.moakiee.pigmeecraft.blockentity.FumoBlockEntity.TAG_WORKSTATION_SOURCE_ID;
        // Legacy records cannot distinguish a replacement from their original source.
        if (!saved.hasUUID(key) || !(level.getBlockEntity(pos) instanceof com.moakiee.pigmeecraft.blockentity.FumoBlockEntity current)) return true;
        try { return saved.getUUID(key).equals(current.workstationSourceId()); }
        catch (IllegalStateException malformed) { return true; }
    }

    private static boolean controllerPending(PigmeeActorStore.Record record) {
        return record.origin != null && record.origin.contains("Controller") && !record.origin.getBoolean("ControllerCommitted");
    }

    static boolean confirmedControllerRollback(PigmeeActorStore.Record record) {
        return record.state == PigmeeActorStore.State.QUARANTINED && controllerPending(record)
                && record.origin.getBoolean("ControllerRolledBack");
    }

    private void checkActiveCapacity() {
        if (store.live.size() + activating.size() >= PigmeeCommonConfig.maxActiveWorkstationActors()) throw new PigmeeWorkstationFailure("active_limit", "Active workstation body limit reached");
    }

    PigmeeServerPlayer resumeForControl(ServerPlayer owner, UUID id) {
        var record = require(id);
        if (record.state == PigmeeActorStore.State.CARRIED) {
            throw new PigmeeWorkstationFailure("carried", "Pigmee is " + record.state);
        }
        if (record.state != PigmeeActorStore.State.DORMANT) throw new IllegalStateException("Pigmee is " + record.state);
        var position = record.playerData.getList("Pos", net.minecraft.nbt.Tag.TAG_DOUBLE);
        boolean sameDimension = owner.level().dimension().location().toString().equals(record.playerData.getString("Dimension"));
        boolean inRange = sameDimension
                ? owner.distanceToSqr(position.getDouble(0), position.getDouble(1), position.getDouble(2)) <= PigmeeControlLeases.controlRangeSquared()
                : PigmeeCrossDimensionView.supported(owner);
        if (owner.server != server || !inRange) {
            throw new PigmeeWorkstationFailure("range", "Parked Pigmee is outside the current control range or a compatible remote view is unavailable");
        }
        return activate(id);
    }

    void controlReleased(PigmeeServerPlayer actor) {
        if (store.live.get(actor.getUUID()) == actor) {
            require(actor.getUUID()).idleSince = server.overworld().getGameTime();
        }
    }

    public void deactivate(UUID id) {
        checkThread();
        if (detaching.contains(id)) return;
        var record = require(id);
        if (record.state != PigmeeActorStore.State.ACTIVE) return;
        var actor = store.live.get(id);
        // Native callbacks can request a stop before inventory or death settlement finishes.
        if (actor != null && (actor.processingDeath() || actor.processingAction() || actor.processingBodyTick())) { actor.requestDeactivation(); return; }
        if (actor != null && actor.deathSettled()) settleDeath(actor);
        else detach(record, PigmeeActorStore.State.DORMANT);
    }

    private void detach(PigmeeActorStore.Record record, PigmeeActorStore.State state) {
        if (!detaching.add(record.id)) return;
        try {
            PigmeeServerPlayer actor = store.live.get(record.id);
            ServerPlayer previousController = controls.controller(record.id);
            if (actor != null) actor.requestDeactivation();
            commands.revoke(record.id);
            controls.releaseActor(record.id, actor != null && actor.deathSettled() ? "actor_dead" : null);
            boolean notifyDeath = false;
            if (actor != null) {
                actor.detach(); // Close and native removal callbacks finish before the saved inventory is captured.
                if (actor.deathSettled()) {
                    notifyDeath = record.death == null;
                    if (notifyDeath) {
                        var owner = server.getPlayerList().getPlayer(record.owner);
                        if (owner != null) record.ownerName = owner.getGameProfile().getName();
                        record.death = actor.confirmedDeath(record.ownerName.isEmpty() ? record.owner.toString() : record.ownerName);
                    }
                    state = PigmeeActorStore.State.DEAD;
                }
                store.snapshot(record, actor);
                store.live.remove(record.id, actor);
            }
            record.state = state != PigmeeActorStore.State.DEAD && controllerPending(record) ? PigmeeActorStore.State.QUARANTINED : state;
            store.setDirty();
            if (actor != null) {
                server.getPlayerList().broadcastAll(new ClientboundPlayerInfoRemovePacket(List.of(record.id)));
                PigmeeNetwork.sendToAllPlayers(new PigmeeIdentityPacket(record.id, -1));
            }
            if (notifyDeath && record.death != null) {
                var deathEvent = PigmeeStatusQueries.deathJson(record.death);
                deathEvent.addProperty("death_message", record.death.message().getString());
                events.publish("death", record.owner, record.id, deathEvent);
            }
            publishLoading(record, record.playerData.getString("Dimension"), false);
            if (notifyDeath && record.death != null) {
                boolean broadcast = PigmeeCommonConfig.broadcastWorkstationDeaths()
                        && !Boolean.getBoolean("pigmeecraft.pigmeeDeathBroadcastDisabled");
                if (broadcast) {
                    server.getPlayerList().broadcastSystemMessage(record.death.message(), false);
                } else if (previousController != null && !previousController.hasDisconnected()) {
                    // Displaced controllers still receive the dedicated proxy death notice without triggering native player death UI.
                    previousController.sendSystemMessage(record.death.message());
                }
            }
        } finally {
            PigmeeChunkTickets.releaseAll(server, record.id);
            detaching.remove(record.id);
        }
    }

    void restore() {
        if (!store.writable()) return;
        for (var record : new ArrayList<>(store.records.values())) {
            if (record.state == PigmeeActorStore.State.ACTIVE) {
                try { activate(record.id); }
                catch (RuntimeException failed) {
                    record.state = PigmeeActorStore.State.QUARANTINED;
                    record.diagnostic = failed.getMessage();
                    store.setDirty();
                }
            }
        }
        PigmeeChunkTickets.releaseStaleAfterRestore(server, store);
    }

    void afterTick() {
        PigmeeChunkTickets.tick(server, store);
        long total = 0; for (var body : store.live.values()) if (body.performance.lastServerTick == server.getTickCount()) total += body.performance.tick.last(); performance.bodyTickTotal.add(total);
        long started = System.nanoTime();
        commandQueue.drain(commands);
        performance.queueDrain.add(System.nanoTime() - started);
        controls.tick();
        commands.tick();
        int idleGrace = PigmeeCommonConfig.workstationIdleGraceTicks();
        long now = server.overworld().getGameTime();
        for (var actor : new ArrayList<>(store.live.values())) {
            UUID id = actor.getUUID();
            if (active(id) != actor) continue; // Another body's native removal callback can change the live set.
            if (actor.deathSettled()) settleDeath(actor);
            else if (actor.isRemoved()) {
                var record = require(id);
                record.diagnostic = "Unexpected removal; manual inspection required";
                detach(record, PigmeeActorStore.State.QUARANTINED);
            } else if (actor.deactivationRequested() || (idleGrace > 0 && !controls.controlsActor(id) && !commands.controlsActor(id)
                    && now - require(id).idleSince >= idleGrace)) {
                deactivate(id);
            }
        }
    }

    private void settleDeath(PigmeeServerPlayer actor) {
        detach(require(actor.getUUID()), PigmeeActorStore.State.DEAD);
    }

    void shutdown() {
        stopping = true;
        commandQueue.close();
        events.close();
        if (httpGateway != null) { httpGateway.close(); httpGateway = null; }
        commands.shutdown();
        // Dormant/dead bodies may still have generation and save callbacks to unload.
        drainingShutdown |= markedRunning;
        for (var record : new ArrayList<>(store.records.values())) {
            var actor = store.live.get(record.id);
            if (actor != null) {
                if (actor.deathSettled()) settleDeath(actor);
                else detach(record, PigmeeActorStore.State.ACTIVE);
            }
        }
        PigmeeChunkTickets.clearServer(server);
        store.cleanShutdown = true;
        store.setDirty();
        cleanSnapshot = store.save(new CompoundTag());
    }

    private void markRunning() {
        if (markedRunning) return;
        try {
            Files.createDirectories(runningMarker.getParent());
            // Flush a crash guard BEFORE a saved inventory can become an active body.
            try (FileChannel marker = FileChannel.open(runningMarker, StandardOpenOption.CREATE,
                    StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)) {
                marker.write(ByteBuffer.wrap(new byte[] {1}));
                marker.force(true);
            }
            markedRunning = true;
        } catch (IOException failure) {
            throw new UncheckedIOException("Cannot establish Pigmee crash guard", failure);
        }
    }

    void finishedStopping() {
        if (cleanSnapshot == null || !store.writable()) return;
        try {
            // SavedData reports write failures only in logs. Read back before releasing the guard.
            CompoundTag disk;
            try (var input = Files.newInputStream(savePath)) {
                disk = NbtIo.readCompressed(input);
            }
            if (cleanSnapshot.equals(disk.getCompound("data"))) Files.deleteIfExists(runningMarker);
        } catch (IOException failure) {
            // Keep the guard. Recovery remains quarantined rather than restoring stale inventory.
            com.mojang.logging.LogUtils.getLogger().error("Pigmee clean save could not be verified", failure);
        }
    }

    public PigmeeServerPlayer active(UUID id) { return store.live.get(id); }
    public PigmeeDeathRecord death(UUID id) { return require(id).death; }
    PigmeeDeathRecovery.Result recoverDeathInventory(ServerPlayer owner, UUID id) {
        checkAdmission();
        var record = require(id);
        if (record.state != PigmeeActorStore.State.DEAD || record.death == null || detaching.contains(id)) {
            throw new IllegalStateException("Pigmee death has not settled");
        }
        verifyRecoveryOwner(owner, id);
        if (!recoveringOwners.add(owner.getUUID())) throw new IllegalStateException("Pigmee recovery is already running");
        try {
            saveDeathSource(record);
            verifyRecoveryOwner(owner, id);
            return PigmeeDeathRecovery.claim(owner, record, () -> verifyRecoveryOwner(owner, id));
        } finally {
            recoveringOwners.remove(owner.getUUID());
        }
    }

    private void saveDeathSource(PigmeeActorStore.Record record) {
        if (record.deathSaved) return;
        var root = new CompoundTag();
        root.put("data", store.save(new CompoundTag()));
        NbtUtils.addCurrentDataVersion(root);
        try {
            Files.createDirectories(savePath.getParent());
            Path temp = Files.createTempFile(savePath.getParent(), PigmeeActorStore.KEY, ".tmp");
            try {
                NbtIo.writeCompressed(root, temp.toFile());
                try {
                    Files.move(temp, savePath, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
                } catch (AtomicMoveNotSupportedException unsupported) {
                    Files.move(temp, savePath, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(temp);
            }
            record.deathSaved = true;
        } catch (IOException failure) {
            com.mojang.logging.LogUtils.getLogger().warn("Could not commit Pigmee death source {}", record.id, failure);
            throw new IllegalStateException("The Pigmee death record could not be saved. Retry after the save is available.", failure);
        }
    }

    private void verifyRecoveryOwner(ServerPlayer owner, UUID id) {
        checkAdmission();
        if (owner.server != server || !controls.canControl(owner, id)) {
            throw new PigmeeWorkstationFailure("recover_bind", "Pigmee recovery requires its owner and the bound remote");
        }
    }

    public boolean ownedBy(UUID id, UUID owner) {
        var record = store.records.get(id);
        return record != null && record.owner.equals(owner);
    }
    public int activeCount() { return store.live.size(); }
    public List<UUID> ids() { return List.copyOf(store.records.keySet()); }
    public String status(UUID id) {
        var record = require(id);
        return id + " owner=" + record.owner + " variant=" + record.variant + " state=" + record.state + " " + record.diagnostic;
    }

    private PigmeeActorStore.Record require(UUID id) {
        var record = store.records.get(id);
        if (record == null) throw new IllegalArgumentException("Unknown Pigmee identity " + id);
        return record;
    }

    private void sendProfile(PigmeeServerPlayer actor) {
        server.getPlayerList().broadcastAll(profilePacket(List.of(actor)));
    }

    void informViewer(ServerPlayer viewer) {
        if (!store.live.isEmpty()) viewer.connection.send(profilePacket(List.copyOf(store.live.values())));
    }

    public static ClientboundPlayerInfoUpdatePacket profilePacket(List<PigmeeServerPlayer> actors) {
        // ADD_PLAYER supplies tracking identity; UPDATE_LISTED is deliberately absent.
        return new ClientboundPlayerInfoUpdatePacket(EnumSet.of(
                ClientboundPlayerInfoUpdatePacket.Action.ADD_PLAYER,
                ClientboundPlayerInfoUpdatePacket.Action.UPDATE_GAME_MODE,
                ClientboundPlayerInfoUpdatePacket.Action.UPDATE_DISPLAY_NAME), new ArrayList<ServerPlayer>(actors));
    }
}
