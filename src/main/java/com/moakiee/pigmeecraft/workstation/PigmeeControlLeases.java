package com.moakiee.pigmeecraft.workstation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;

/** Ephemeral server-thread leases. Never serialized or inferred from item NBT. */
public final class PigmeeControlLeases {
    public static final double LOCAL_VIEW_LIMIT = 32;
    public static final int HANDSHAKE_TIMEOUT_TICKS = 120;
    private final PigmeeActorManager manager;
    private final Map<UUID, Lease> actors = new HashMap<>();
    private final Map<UUID, Lease> owners = new HashMap<>();
    private final java.util.Set<UUID> acquiringOwners = new java.util.HashSet<>();
    private final java.util.Set<UUID> releasingActors = new java.util.HashSet<>();
    PigmeeControlLeases(PigmeeActorManager manager) { this.manager = manager; }
    ServerPlayer controller(UUID actor) { var lease = actors.get(actor); return lease == null ? null : lease.controller; }
    public static final class Lease {
        public final UUID token = UUID.randomUUID();
        public final ServerPlayer controller;
        public final PigmeeServerPlayer actor;
        private final net.minecraft.server.level.ServerLevel controllerLevel, actorLevel;
        private PigmeeRemoteView remote;
        private PigmeeCrossDimensionView dimension;
        final PigmeeMenuBridge menus = new PigmeeMenuBridge(this);
        private int actionSequence = -1, lastActionTick = -1, lastReleaseTick = -1, lastBreakReleaseTick = -1;
        private int lastCloseTick = -1;
        private UUID lastCloseGeneration;
        private final java.util.Set<net.minecraft.world.level.saveddata.maps.MapId> sentMaps = new java.util.HashSet<>();
        private int menuRequestTick = -1, menuRequests;
        String actionResult = "ready";
        private java.util.List<net.minecraft.world.item.ItemStack> sentInventory;
        private PigmeeMenuStatePacket sentMenu;
        private int deadline, sequence = -1, lastInputTick = -1;
        private boolean ready = true;
        volatile boolean wireMetricsActive;
        boolean ready() { return ready; }
        private Lease(ServerPlayer controller, PigmeeServerPlayer actor) {
            this.controller = controller;
            this.actor = actor;
            controllerLevel = controller.serverLevel();
            actorLevel = actor.serverLevel();
            deadline = controller.server.getTickCount() + 40;
        }
        boolean levelsUnchanged() {
            return controller.serverLevel() == controllerLevel && actor.serverLevel() == actorLevel;
        }
    }
    private void checkThread(ServerPlayer player) {
        if (!PigmeeWorkstationRuntime.enabled() || !player.server.isSameThread()) throw new IllegalStateException("Control requires the enabled server thread");
    }
    private boolean authorized(ServerPlayer owner, PigmeeServerPlayer actor) {
        return canControl(owner, actor.getUUID()) && actor.isAlive() && !actor.isRemoved() && !actor.deactivationRequested()
                && manager.active(actor.getUUID()) == actor
                && (actor.level() == owner.level() ? owner.distanceToSqr(actor) <= controlRangeSquared()
                        : PigmeeCrossDimensionView.supported(owner));
    }
    boolean canControl(ServerPlayer owner, UUID id) {
        return !owner.isFakePlayer() && !owner.isSpectator() && owner.isAlive() && !owner.isRemoved()
                && manager.ownedBy(id, owner.getUUID()) && (bound(owner.getMainHandItem(), id) || bound(owner.getOffhandItem(), id));
    }
    static double controlRangeSquared() {
        double range = PigmeeRemoteView.enabled() ? PigmeeRemoteView.MAX_DISTANCE : LOCAL_VIEW_LIMIT;
        return range * range;
    }
    private static boolean validRange(Lease lease) {
        if (!lease.levelsUnchanged()) return false;
        if (lease.dimension != null) return PigmeeCrossDimensionView.supported(lease.controller);
        return lease.remote == null ? lease.controller.distanceToSqr(lease.actor) <= LOCAL_VIEW_LIMIT * LOCAL_VIEW_LIMIT : lease.remote.valid();
    }
    private static boolean bound(net.minecraft.world.item.ItemStack stack, UUID id) {
        return stack.getItem() instanceof PigmeeRemoteControlItem && id.equals(PigmeeRemoteControlItem.bound(stack));
    }
    public Lease acquire(ServerPlayer owner, UUID actorId) {
        checkThread(owner);
        manager.checkAdmission();
        if (!canControl(owner, actorId)) throw new PigmeeWorkstationFailure("control", "Control requires your bound remote and a living, non-spectator player");
        if (!acquiringOwners.add(owner.getUUID())) throw new IllegalStateException("Control renewal is already in progress");
        PigmeeServerPlayer resumed = null;
        try {
            var actor = manager.active(actorId);
            if (actor == null) {
                resumed = manager.resumeForControl(owner, actorId);
                actor = resumed;
            }
            if (!authorized(owner, actor)) throw new PigmeeWorkstationFailure("range", "Pigmee is outside the current control range or a compatible remote view is unavailable");
            if (actor.processingAction() || releasingActors.contains(actorId)) throw new IllegalStateException("Pigmee is completing an action or releasing control");
            boolean preemptedAi = manager.commands().revoke(actorId);
            var existing = actors.get(actorId);
            if (existing != null && existing.controller != owner) throw new IllegalStateException("Pigmee already controlled");
            releaseOwner(owner);
            // Closing an old native menu can synchronously stop or remove the body.
            if (!authorized(owner, actor)) throw new IllegalStateException("Pigmee became unavailable during control renewal");
            var lease = new Lease(owner, actor);
            actors.put(actorId, lease); owners.put(owner.getUUID(), lease); actor.clearControlInput();
            try {
                if (actor.level() != owner.level()) {
                    lease.dimension = new PigmeeCrossDimensionView(lease);
                } else if (PigmeeRemoteView.enabled()) {
                    lease.remote = new PigmeeRemoteView(lease); lease.remote.tick();
                }
                if (!isCurrent(owner, lease.token) || !authorized(owner, actor)) throw new IllegalStateException("Control was revoked while opening the view");
                publishLease(lease, "acquired");
                if (preemptedAi) {
                    owner.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.pigmeecraft.pigmee_preempted_ai"), true);
                }
                return lease;
            } catch (RuntimeException | Error failure) { release(lease); throw failure; }
        } catch (RuntimeException | Error failure) {
            if (resumed != null && manager.active(actorId) == resumed && !controlsActor(actorId)) {
                try { manager.deactivate(actorId); }
                catch (RuntimeException | Error cleanup) { failure.addSuppressed(cleanup); }
            }
            throw failure;
        } finally { acquiringOwners.remove(owner.getUUID()); }
    }
    void awaitReady(Lease lease) {
        lease.ready = false;
        lease.actionResult = "loading";
        lease.deadline = lease.controller.server.getTickCount() + HANDSHAKE_TIMEOUT_TICKS;
    }
    public boolean confirmReady(ServerPlayer owner, UUID token) {
        checkThread(owner);
        var lease = owners.get(owner.getUUID());
        if (lease == null || lease.controller != owner || !lease.token.equals(token)) return false;
        int now = owner.server.getTickCount();
        if (!authorized(owner, lease.actor) || !validRange(lease) || now > lease.deadline) { release(lease); return false; }
        if (lease.ready) return false;
        var pos = lease.actor.chunkPosition();
        if (lease.actor.serverLevel().getChunkSource().getChunkNow(pos.x, pos.z) == null) return false;
        if (lease.dimension != null && !lease.dimension.tracks(pos.x, pos.z)) return false;
        if (lease.remote != null && !lease.remote.tracks(pos.x, pos.z)
                && !(owner.getChunkTrackingView().contains(pos) && !owner.connection.chunkSender.isPending(pos.toLong()))) return false;
        lease.ready = true;
        lease.deadline = now + 40;
        lease.actionResult = "ready";
        sendState(lease, true);
        return true;
    }
    public boolean input(ServerPlayer owner, UUID token, int sequence, int flags, float yaw, float pitch) {
        checkThread(owner);
        var lease = owners.get(owner.getUUID());
        if (lease == null || lease.controller != owner || !lease.token.equals(token)) return false;
        if (!authorized(owner, lease.actor) || !validRange(lease) || owner.server.getTickCount() > lease.deadline) { release(lease); return false; }
        if (!lease.ready) return false;
        if (sequence < 0 || sequence <= lease.sequence || !Float.isFinite(yaw) || !Float.isFinite(pitch) || (flags & ~127) != 0) return false;
        int now = owner.server.getTickCount();
        if (lease.lastInputTick == now) return false; // At most one movement update per server tick.
        lease.sequence = sequence; lease.lastInputTick = now; lease.deadline = now + 40;
        lease.actor.controlInput(lease.menus.visible() ? 0 : flags, yaw, pitch);
        return true;
    }
    /** Actions have a separate replay counter and never renew a movement heartbeat lease. */
    public boolean action(ServerPlayer owner, UUID token, int sequence, int action, int slot, float yaw, float pitch) {
        checkThread(owner);
        var lease = owners.get(owner.getUUID());
        if (lease == null || lease.controller != owner || !lease.token.equals(token)) return false;
        int now = owner.server.getTickCount();
        if (!authorized(owner, lease.actor) || !validRange(lease) || now > lease.deadline) { release(lease); return false; }
        if (!lease.ready) return false;
        if (lease.actor.processingAction()) return false;
        if (sequence < 0 || sequence <= lease.actionSequence || action < 0 || action > PigmeeControlActionPacket.OPEN_CURIOS
                || slot < 0 || slot > 8 || !Float.isFinite(yaw) || !Float.isFinite(pitch)) return false;
        if ((action == PigmeeNativeActions.CATALOG_PREVIOUS || action == PigmeeNativeActions.CATALOG_NEXT) && !lease.menus.pageable()) return false;
        if (lease.menus.visible() && action != PigmeeNativeActions.OPEN_INVENTORY && action != PigmeeNativeActions.CLOSE_MENU
                && action != PigmeeNativeActions.OPEN_CREATIVE && action != PigmeeNativeActions.CATALOG_PREVIOUS && action != PigmeeNativeActions.CATALOG_NEXT
                && action != PigmeeControlActionPacket.OPEN_CURIOS
                && action != PigmeeNativeActions.RELEASE_USE && action != PigmeeNativeActions.STOP_BREAK) return false;
        // An explicit release must not get lost behind another action in the same tick.
        if (action == PigmeeNativeActions.CLOSE_MENU) {
            if (!lease.menus.visible() || lease.lastCloseTick == now && lease.menus.generation().equals(lease.lastCloseGeneration)) return false;
            lease.lastCloseTick = now; lease.lastCloseGeneration = lease.menus.generation();
        } else if (action == PigmeeNativeActions.RELEASE_USE) {
            if (lease.lastReleaseTick == now) return false;
            lease.lastReleaseTick = now;
        } else if (action == PigmeeNativeActions.STOP_BREAK) {
            if (lease.lastBreakReleaseTick == now) return false;
            lease.lastBreakReleaseTick = now;
        } else if (lease.lastActionTick == now) return false;
        if (action != PigmeeNativeActions.RELEASE_USE && action != PigmeeNativeActions.STOP_BREAK && action != PigmeeNativeActions.CLOSE_MENU
                && !manager.performance.claim(lease.actor.getUUID(), now)) return false;
        lease.actionSequence = sequence;
        if (action != PigmeeNativeActions.RELEASE_USE && action != PigmeeNativeActions.STOP_BREAK && action != PigmeeNativeActions.CLOSE_MENU) lease.lastActionTick = now;
        lease.actor.setYRot(net.minecraft.util.Mth.wrapDegrees(yaw));
        lease.actor.setYHeadRot(lease.actor.getYRot());
        lease.actor.setXRot(net.minecraft.util.Mth.clamp(pitch, -90, 90));
        lease.actor.beginAction(() -> owners.get(owner.getUUID()) == lease && authorized(owner, lease.actor) && validRange(lease));
        try {
            if (action == PigmeeNativeActions.OPEN_INVENTORY) { lease.menus.inventory(); lease.actionResult = "menu_opened"; }
            else if (action == PigmeeNativeActions.CLOSE_MENU) { lease.menus.close(); lease.actionResult = "released"; }
            else if (action == PigmeeControlActionPacket.OPEN_CURIOS) {
                lease.actionResult = lease.menus.curios() ? "menu_opened" : "curios_unavailable";
            }
            else if (action == PigmeeNativeActions.OPEN_CREATIVE) {
                if (!PigmeeCreativeMenu.permitted(lease.actor)) lease.actionResult = "creative_required";
                else {
                    try { lease.menus.creative(manager.creativeCatalog().entries(lease.actor)); lease.actionResult = "menu_opened"; }
                    catch (RuntimeException | LinkageError unavailable) {
                        lease.actionResult = "catalog_unavailable";
                        com.mojang.logging.LogUtils.getLogger().warn("Pigmee creative catalog failed", unavailable);
                    }
                }
            }
            else if (action == PigmeeNativeActions.CATALOG_PREVIOUS || action == PigmeeNativeActions.CATALOG_NEXT) {
                lease.menus.page(action == PigmeeNativeActions.CATALOG_NEXT ? 1 : -1);
                lease.actionResult = lease.menus.visible() ? "menu_opened" : "container_unavailable";
            }
            else lease.actionResult = PigmeeNativeActions.perform(lease.actor, action, slot, lease.actor::nativeActionCurrent);
            if (lease.actor.nativeActionCurrent() && !lease.menus.visible()) lease.menus.adopt();
        } finally {
            lease.actor.endAction();
        }
        if (isCurrent(owner, lease.token)) {
            if (!authorized(owner, lease.actor)) release(lease); else sendState(lease, true);
        }
        return true;
    }

    public boolean menuClick(ServerPlayer owner, PigmeeMenuClickPacket packet) {
        checkThread(owner);
        var lease = owners.get(owner.getUUID());
        if (lease == null || lease.controller != owner || !lease.token.equals(packet.token())) return false;
        // Native callbacks may try a nested request before the current click has settled.
        // No transient acknowledgement may supersede the outer click's response.
        if (lease.actor.processingAction()) return false;
        int response = processMenuClick(owner, lease, packet);
        if (isCurrent(owner, lease.token)) {
            if (!authorized(owner, lease.actor)) release(lease);
            else { lease.menus.reply(packet, response); sendState(lease, true, true); }
        }
        return response == PigmeeMenuStatePacket.ACCEPTED;
    }
    void closeReloadedMenus() {
        for (var lease : new ArrayList<>(actors.values())) {
            if (!lease.menus.pageable()) continue;
            if (lease.actor.processingAction()) { release(lease); continue; }
            lease.actor.beginAction(() -> isCurrent(lease.controller, lease.token) && authorized(lease.controller, lease.actor));
            try { lease.menus.close(); } finally { lease.actor.endAction(); }
            if (isCurrent(lease.controller, lease.token)) sendState(lease, true);
        }
    }
    private int processMenuClick(ServerPlayer owner, Lease lease, PigmeeMenuClickPacket packet) {
        int now = owner.server.getTickCount();
        if (!authorized(owner, lease.actor) || !validRange(lease) || now > lease.deadline) { release(lease); return PigmeeMenuStatePacket.REJECTED; }
        if (!lease.ready) return PigmeeMenuStatePacket.REJECTED;
        if (lease.menuRequestTick != now) { lease.menuRequestTick = now; lease.menuRequests = 0; }
        if (++lease.menuRequests > 8) return PigmeeMenuStatePacket.BUSY;
        lease.actor.beginAction(() -> isCurrent(owner, lease.token) && authorized(owner, lease.actor) && validRange(lease));
        try {
            lease.menus.refresh();
            if (!lease.actor.nativeActionCurrent() || packet.sequence() < 0 || packet.sequence() <= lease.actionSequence) return PigmeeMenuStatePacket.REJECTED;
            int validation = lease.menus.validation(packet);
            if (validation != PigmeeMenuStatePacket.ACCEPTED) return validation;
            if (lease.lastActionTick == now) return PigmeeMenuStatePacket.BUSY;
            if (!manager.performance.claim(lease.actor.getUUID(), now)) return PigmeeMenuStatePacket.BUSY;
            lease.actionSequence = packet.sequence(); lease.lastActionTick = now;
            lease.menus.click(packet); return PigmeeMenuStatePacket.ACCEPTED;
        } finally { lease.actor.endAction(); }
    }
    private void sendState(Lease lease, boolean active) {
        sendState(lease, active, false);
    }
    void open(Lease lease) {
        try {
            awaitReady(lease);
            PigmeeWireMetrics.bind(lease);
            var packet = PigmeeControlStatePacket.opening(lease);
            PigmeeSnapshotPacket.send(lease.controller, packet); lease.sentInventory = packet.inventory();
            if (lease.dimension != null) lease.dimension.open();
        } catch (RuntimeException failure) {
            release(lease);
            com.mojang.logging.LogUtils.getLogger().warn("Could not open Pigmee control view", failure);
            throw new IllegalStateException("Could not open the Pigmee control view", failure);
        }
    }
    private void sendState(Lease lease, boolean active, boolean acknowledge) {
        if (lease.controller.connection != null) {
            boolean changed = lease.sentInventory == null;
            if (!changed) for (int slot = 0; slot < 41; slot++) if (!net.minecraft.world.item.ItemStack.matches(lease.actor.getInventory().getItem(slot), lease.sentInventory.get(slot))) { changed = true; break; }
            var state = PigmeeControlStatePacket.of(lease, active, changed);
            PigmeeSnapshotPacket.send(lease.controller, state);
            if (changed) lease.sentInventory = state.inventory();
            var menu = lease.menus.snapshot(); var previous = lease.sentMenu;
            if (previous == null || menu.visible() != previous.visible() || !menu.menuToken().equals(previous.menuToken())
                    || menu.revision() != previous.revision() || !menu.title().equals(previous.title())) {
                PigmeeSnapshotPacket.send(lease.controller, menu);
            } else if ((acknowledge || menu.replySequence() != previous.replySequence() || menu.replyStatus() != previous.replyStatus())
                    && menu.replySequence() >= 0 && menu.replyStatus() != PigmeeMenuStatePacket.NONE) {
                net.neoforged.neoforge.network.PacketDistributor.sendToPlayer(lease.controller,
                        new PigmeeMenuReplyPacket(menu.token(), menu.menuToken(), menu.revision(), menu.replySequence(), menu.replyStatus()));
            }
            lease.sentMenu = menu;
            if (active) syncMaps(lease);
        }
    }
    private static java.util.Set<net.minecraft.world.level.saveddata.maps.MapId> handMaps(Lease lease) {
        var result = new java.util.HashSet<net.minecraft.world.level.saveddata.maps.MapId>();
        for (var hand : net.minecraft.world.InteractionHand.values()) {
            var stack = lease.actor.getItemInHand(hand);
            if (stack.getItem() instanceof net.minecraft.world.item.MapItem) {
                var id = stack.get(net.minecraft.core.component.DataComponents.MAP_ID); if (id != null) result.add(id);
            }
        }
        return result;
    }
    private boolean mapViewerCurrent(Lease lease) {
        return lease.controller.server.isRunning() && isCurrent(lease.controller, lease.token) && authorized(lease.controller, lease.actor)
                && validRange(lease) && lease.controller.server.getTickCount() <= lease.deadline
                && lease.controller.connection != null && lease.controller.connection.isAcceptingMessages();
    }
    private void syncMaps(Lease lease) {
        if (!mapViewerCurrent(lease)) return;
        var current = handMaps(lease); lease.sentMaps.retainAll(current);
        for (var id : current) if (!lease.sentMaps.contains(id)) {
            var data = lease.actor.serverLevel().getMapData(id); if (data == null) continue;
            var decorations = java.util.stream.StreamSupport.stream(data.getDecorations().spliterator(), false).toList();
            lease.controller.connection.send(new net.minecraft.network.protocol.game.ClientboundMapItemDataPacket(id, data.scale, data.locked,
                    decorations, new net.minecraft.world.level.saveddata.maps.MapItemSavedData.MapPatch(0, 0, 128, 128, data.colors.clone())));
            lease.sentMaps.add(id);
        }
    }
    void forwardMap(PigmeeServerPlayer actor, net.minecraft.network.protocol.game.ClientboundMapItemDataPacket packet) {
        var lease = actors.get(actor.getUUID());
        if (lease == null || lease.actor != actor || !mapViewerCurrent(lease)) return;
        var current = handMaps(lease); lease.sentMaps.retainAll(current);
        if (!current.contains(packet.mapId())) return;
        if (!lease.sentMaps.contains(packet.mapId())) syncMaps(lease);
        else lease.controller.connection.send(packet);
    }
    private static boolean isDirectActorAudio(net.minecraft.network.protocol.Packet<?> packet) {
        return packet instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket
                || packet instanceof net.minecraft.network.protocol.game.ClientboundSoundEntityPacket
                || packet instanceof net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
    }
    private static boolean isBroadcastAudio(net.minecraft.network.protocol.Packet<?> packet) {
        return packet instanceof net.minecraft.network.protocol.game.ClientboundSoundPacket
                || packet instanceof net.minecraft.network.protocol.game.ClientboundSoundEntityPacket
                || packet instanceof net.minecraft.network.protocol.game.ClientboundLevelEventPacket event && !event.isGlobalEvent()
                || packet instanceof net.minecraft.network.protocol.game.ClientboundBlockEventPacket;
    }
    void forwardActorSound(PigmeeServerPlayer actor, net.minecraft.network.protocol.Packet<?> packet) {
        if (!isDirectActorAudio(packet)) return;
        var lease = actors.get(actor.getUUID());
        if (lease == null || lease.actor != actor || lease.dimension != null || !lease.ready || !mapViewerCurrent(lease)) return;
        lease.controller.connection.send(packet);
    }
    public static void forwardBroadcast(net.minecraft.server.MinecraftServer server,
            net.minecraft.world.entity.player.Player except, double x, double y, double z, double radius,
            net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
            net.minecraft.network.protocol.Packet<?> packet) {
        if (!isBroadcastAudio(packet) || !server.isSameThread() || !server.isRunning() || !(radius > 0)) return;
        var manager = PigmeeWorkstationRuntime.existingManager(server);
        if (manager == null) return;
        manager.controls().forwardWorldAudio(except, x, y, z, radius, dimension, packet);
    }
    private void forwardWorldAudio(net.minecraft.world.entity.player.Player except, double x, double y, double z,
            double radius, net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension,
            net.minecraft.network.protocol.Packet<?> packet) {
        if (actors.isEmpty()) return;
        double limit = radius * radius;
        for (var lease : new ArrayList<>(actors.values())) {
            if (!lease.ready || !mapViewerCurrent(lease)) continue;
            var actor = lease.actor;
            var owner = lease.controller;
            if (owner == except || !actor.level().dimension().equals(dimension)) continue;
            if (actor.distanceToSqr(x, y, z) >= limit) continue;
            if (packet instanceof net.minecraft.network.protocol.game.ClientboundBlockEventPacket blockEvent) {
                int cx = blockEvent.getPos().getX() >> 4, cz = blockEvent.getPos().getZ() >> 4;
                if (lease.dimension != null) {
                    if (!lease.dimension.tracks(cx, cz)) continue;
                } else if (lease.remote == null || !lease.remote.tracks(cx, cz)) {
                    continue;
                }
            }
            if (lease.dimension != null) {
                lease.dimension.accept(packet);
            } else {
                // Vanilla PlayerList.broadcast already sent to the controller when inside the same radius.
                if (owner.level().dimension().equals(dimension) && owner.distanceToSqr(x, y, z) < limit) continue;
                owner.connection.send(packet);
            }
        }
    }

    public void release(ServerPlayer owner, UUID token) {
        checkThread(owner); var lease = owners.get(owner.getUUID());
        if (lease != null && lease.controller == owner && lease.token.equals(token)) release(lease);
    }
    public void releaseOwner(ServerPlayer owner) {
        var lease = owners.get(owner.getUUID());
        if (lease != null && lease.controller == owner) release(lease);
    }
    void releaseActor(UUID id) { releaseActor(id, null); }
    void releaseActor(UUID id, String reason) {
        var lease = actors.get(id);
        if (lease != null) {
            if (reason != null) lease.actionResult = reason;
            release(lease);
        }
    }
    private void release(Lease lease) {
        PigmeeWireMetrics.unbind(lease);
        if (!actors.remove(lease.actor.getUUID(), lease)) return;
        owners.remove(lease.controller.getUUID(), lease);
        releasingActors.add(lease.actor.getUUID());
        try {
            lease.actor.clearControlInput(); lease.actor.stopUsingItem(); lease.actor.breaking.cancel();
            try { lease.menus.close(); }
            finally {
                if (lease.remote != null) lease.remote.close();
                if (lease.dimension != null) lease.dimension.close();
            }
            sendState(lease, false);
            publishLease(lease, "released");
        } finally {
            manager.controlReleased(lease.actor);
            releasingActors.remove(lease.actor.getUUID());
        }
    }
    private void publishLease(Lease lease, String action) {
        var data = new com.google.gson.JsonObject();
        data.addProperty("action", action);
        data.addProperty("mode", "MANUAL");
        data.addProperty("actor_id", lease.actor.getUUID().toString());
        data.addProperty("session_id", lease.token.toString());
        data.addProperty("controller_id", lease.controller.getUUID().toString());
        data.addProperty("control_source", "game_connection");
        if (lease.actionResult != null && !lease.actionResult.isEmpty()) data.addProperty("reason", lease.actionResult);
        manager.events().publish("lease", lease.actor.owner(), lease.actor.getUUID(), data);
    }
    boolean controlsActor(UUID id) { return actors.containsKey(id); }
    void tick() {
        for (var lease : new ArrayList<>(actors.values())) {
            int now = lease.controller.server.getTickCount();
            if (!authorized(lease.controller, lease.actor) || !validRange(lease) || now > lease.deadline) { release(lease); continue; }
            if (lease.remote != null) lease.remote.tick();
            if (lease.dimension != null) {
                try { lease.dimension.tick(); }
                catch (RuntimeException failure) {
                    com.mojang.logging.LogUtils.getLogger().warn("Pigmee dimension view closed", failure);
                    release(lease);
                    continue;
                }
            }
            if (!isCurrent(lease.controller, lease.token)) continue;
            if (!authorized(lease.controller, lease.actor) || !validRange(lease)) { release(lease); continue; }
            // Missing heartbeat stops intent promptly, while native gravity/hunger/damage continue.
            if (!lease.ready || now - lease.lastInputTick > 5) { lease.actor.clearControlInput(); lease.actor.stopUsingItem(); lease.actor.breaking.cancel(); }
            else if (!lease.actor.processingAction()) {
                lease.actor.beginAction(() -> owners.get(lease.controller.getUUID()) == lease
                        && authorized(lease.controller, lease.actor) && validRange(lease));
                try {
                    var result = !lease.actor.breaking.active() || manager.performance.claim(lease.actor.getUUID(), now) ? lease.actor.breaking.tick() : null;
                    if (result != null) lease.actionResult = result;
                } finally { lease.actor.endAction(); }
            }
            if (owners.get(lease.controller.getUUID()) != lease) continue;
            lease.actor.beginAction(() -> isCurrent(lease.controller, lease.token) && authorized(lease.controller, lease.actor) && validRange(lease));
            boolean changed;
            try { changed = lease.menus.refresh(); } finally { lease.actor.endAction(); }
            if (isCurrent(lease.controller, lease.token) && (changed || now % 10 == 0)) sendState(lease, true);
        }
    }
    PigmeeRemoteView remoteView(ServerPlayer viewer) {
        var lease = owners.get(viewer.getUUID());
        return lease != null && lease.controller == viewer ? lease.remote : null;
    }
    PigmeeCrossDimensionView dimensionView(PigmeeServerPlayer actor) {
        var lease = actors.get(actor.getUUID());
        if (lease == null || lease.dimension == null || lease.actor != actor || !lease.levelsUnchanged()
                || !actor.isAlive() || actor.isRemoved() || actor.deactivationRequested()
                || lease.controller.server.getTickCount() > lease.deadline || !canControl(lease.controller, actor.getUUID())) return null;
        return lease.dimension;
    }
    public int count() { return actors.size(); }
    PigmeeServerPlayer actorForToken(ServerPlayer viewer, UUID token) { var lease = owners.get(viewer.getUUID()); return lease != null && lease.controller == viewer && lease.token.equals(token) ? lease.actor : null; }
    public boolean isCurrent(ServerPlayer controller, UUID token) {
        var lease = owners.get(controller.getUUID());
        return lease != null && lease.controller == controller && lease.token.equals(token);
    }
    public boolean isReady(ServerPlayer controller, UUID token) {
        var lease = owners.get(controller.getUUID());
        return lease != null && lease.controller == controller && lease.token.equals(token) && lease.ready;
    }
}
