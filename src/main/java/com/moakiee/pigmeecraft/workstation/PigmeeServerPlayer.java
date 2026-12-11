package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.item.PigmeeFlightSpeed;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.DisconnectionDetails;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.DimensionTransition;

/** A server-owned body, not a logged-in user or NeoForge's inert FakePlayer. */
public final class PigmeeServerPlayer extends ServerPlayer {
    private final UUID owner;
    private final PigmeeVariant variant;
    private int walkingTicks;
    private int controlFlags;
    private boolean deathSettled;
    private boolean processingDeath;
    private boolean processingBodyTick;
    private boolean deactivationRequested;
    private java.util.function.BooleanSupplier actionGuard;
    private boolean blockUseDenied;
    private boolean entityUseDenied;
    private boolean blockBreakDenied;
    private boolean deferredMenuClose;
    private boolean finalizingAction;
    final PigmeeBlockBreaking breaking = new PigmeeBlockBreaking(this);
    final PigmeePerformance.Body performance = new PigmeePerformance.Body();
    private Component currentMenuTitle = Component.translatable("container.inventory");
    private net.minecraft.resources.ResourceLocation deathDimension;
    private Vec3 deathPosition;
    private Component deathReason;
    private Component deathName;
    private long deathTime;
    private long bodyTicks;

    PigmeeServerPlayer(ServerLevel level, UUID id, UUID owner, PigmeeVariant variant) {
        super(level.getServer(), level,
                new GameProfile(id, "[Pigmee_" + id.toString().substring(0, 6) + "]"),
                ClientInformation.createDefault());
        this.owner = owner;
        this.variant = variant;
        this.connection = new LocalListener(this);
    }

    // The vanilla constructor searches the world's spawn before loading the saved position.
    @Override
    public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) {
        return pos;
    }

    public PigmeeVariant variant() { return variant; }
    public boolean hasIntrinsicPhaseFlight() { return PigmeePhaseFlight.active(this); }
    boolean hasCreativeAuthority() { return variant == PigmeeVariant.CREATIVE && gameMode.isCreative() && isCreative(); }
    public UUID owner() { return owner; }
    public long bodyTicks() { return bodyTicks; }
    public boolean deathSettled() { return deathSettled; }
    boolean processingDeath() { return processingDeath; }
    boolean processingBodyTick() { return processingBodyTick; }
    void requestDeactivation() { deactivationRequested = true; }
    boolean deactivationRequested() { return deactivationRequested; }
    boolean processingAction() { return actionGuard != null; }
    void beginAction(java.util.function.BooleanSupplier guard) { actionGuard = guard; blockUseDenied = false; entityUseDenied = false; blockBreakDenied = false; }
    void endAction() {
        boolean valid = nativeActionCurrent();
        finalizingAction = true;
        try {
            if (!valid) { clearControlInput(); stopUsingItem(); breaking.cancel(); closeContainer(); }
            else if (deferredMenuClose) closeContainer();
        } finally { finalizingAction = false; actionGuard = null; }
    }
    public boolean nativeActionCurrent() {
        return actionGuard == null || (!deactivationRequested && isAlive() && !isRemoved() && actionGuard.getAsBoolean());
    }
    public void denyBlockUse() { blockUseDenied = true; }
    boolean blockUseDenied() { return blockUseDenied; }
    public void denyEntityUse() { entityUseDenied = true; }
    boolean entityUseDenied() { return entityUseDenied; }
    public void denyBlockBreak() { blockBreakDenied = true; }
    boolean blockBreakDenied() { return blockBreakDenied; }
    Component menuTitle() { return containerMenu == inventoryMenu ? Component.translatable("container.inventory") : currentMenuTitle; }
    @Override public void closeContainer() {
        // A hook may revoke a lease before clicked() has finished assigning the cursor.
        if (processingAction() && !finalizingAction && !nativeActionCurrent()) { deferredMenuClose = true; return; }
        deferredMenuClose = false;
        super.closeContainer();
    }
    @Override public java.util.OptionalInt openMenu(net.minecraft.world.MenuProvider provider,
            java.util.function.Consumer<net.minecraft.network.RegistryFriendlyByteBuf> extraDataWriter) {
        var result = super.openMenu(provider, extraDataWriter);
        if (result.isPresent() && provider != null) currentMenuTitle = provider.getDisplayName().copy();
        return result;
    }

    @Override
    public boolean isFakePlayer() { return true; }

    @Override
    protected int getPermissionLevel() { return 0; }

    @Override
    public int requestedViewDistance() { return 2; }

    @Override
    public boolean canChangeDimensions(Level from, Level to) { return false; }

    @Override
    public Entity changeDimension(DimensionTransition transition) { return null; }

    /** Bounded diagnostic input. No intention survives stop/start or a server restart. */
    public void walkFor(int ticks) {
        if (ticks < 0 || ticks > 200) throw new IllegalArgumentException("walk ticks must be 0..200");
        walkingTicks = ticks;
    }

    void controlInput(int flags, float yaw, float pitch) {
        walkingTicks = 0;
        controlFlags = flags;
        setYRot(net.minecraft.util.Mth.wrapDegrees(yaw));
        setYHeadRot(getYRot());
        setXRot(net.minecraft.util.Mth.clamp(pitch, -90, 90));
    }

    boolean hasControlInput() { return controlFlags != 0; }

    void clearControlInput() {
        controlFlags = 0; walkingTicks = 0; xxa = 0; zza = 0;
        setJumping(false); setShiftKeyDown(false); setSprinting(false);
    }

    @Override
    public void tick() {
        if (processingBodyTick || isRemoved()) return;
        processingBodyTick = true;
        long tickStarted = System.nanoTime();
        try {
            super.tick();
            if (isRemoved()) return;
            PigmeePhaseFlight.tick(this);
            // Real players receive Player.tick() from their connection. This connection is never
            // registered with ServerConnectionListener: the world is the only tick owner here.
            zza = walkingTicks-- > 0 && isAlive() ? 1.0F : 0.0F;
            if (walkingTicks < 0) walkingTicks = 0;
            if (controlFlags != 0 && isAlive()) {
                zza = ((controlFlags & 1) != 0 ? 1 : 0) - ((controlFlags & 2) != 0 ? 1 : 0);
                xxa = ((controlFlags & 4) != 0 ? 1 : 0) - ((controlFlags & 8) != 0 ? 1 : 0);
            } else xxa = 0;
            boolean flying = getAbilities().flying && mayFly() && isAlive() && !isPassenger();
            boolean jump = (controlFlags & 16) != 0;
            setJumping(jump && !flying && isAlive());
            setShiftKeyDown((controlFlags & 32) != 0);
            setSprinting((controlFlags & 64) != 0 && zza > 0);
            if (flying) {
                int vertical = (jump ? 1 : 0) - (isShiftKeyDown() ? 1 : 0);
                if (vertical != 0) {
                    // LocalPlayer.aiStep supplies this impulse for a connected player.
                    float speed = PigmeeFlightSpeed.scale(this, getAbilities().getFlyingSpeed());
                    setDeltaMovement(getDeltaMovement().add(0, vertical * speed * 3.0F, 0));
                }
            }
            if (jump && !flying && isAlive() && net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                PigmeeMekanismOperations.tickWithAscend(this);
            } else {
                doTick();
            }
            bodyTicks++;
            if (!isRemoved()) serverLevel().getChunkSource().move(this);
        } finally { performance.tick.add(System.nanoTime() - tickStarted); performance.lastServerTick = server.getTickCount(); processingBodyTick = false; }
    }

    @Override public void travel(Vec3 input) {
        if (!PigmeePhaseFlight.active(this) || isPassenger()) {
            super.travel(input);
            return;
        }
        // Scope collision bypass to native travel so ordinary interaction and tick hooks see the normal body.
        boolean previous = noPhysics;
        noPhysics = true;
        try { super.travel(input); }
        finally { noPhysics = previous; }
    }

    @Override public void move(MoverType type, Vec3 movement) {
        if (noPhysics && PigmeePhaseFlight.active(this) && !PigmeePhaseFlight.allowsMove(this, movement)) {
            setDeltaMovement(Vec3.ZERO);
            return;
        }
        super.move(type, movement);
    }

    @Override public boolean isInWall() {
        return (!PigmeePhaseFlight.active(this) || isPassenger()) && super.isInWall();
    }

    @Override
    public boolean drop(boolean dropStack) {
        var inventory = getInventory();
        var selected = inventory.getSelected();
        if (selected.isEmpty() || !selected.onDroppedByPlayer(this)) return false;
        if (!nativeActionCurrent() || inventory.getSelected() != selected) return false;
        if (isUsingItem() && getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND
                && (dropStack || selected.getCount() == 1)) {
            stopUsingItem();
        }
        var dropped = inventory.removeFromSelected(dropStack);
        containerMenu.findSlot(inventory, inventory.selected)
                .ifPresent(slot -> containerMenu.setRemoteSlot(slot, inventory.getSelected()));
        return net.neoforged.neoforge.common.CommonHooks.onPlayerTossEvent(this, dropped, true) != null;
    }

    @Override
    protected void checkFallDamage(double deltaY, boolean grounded, BlockState state, BlockPos pos) {
        // Vanilla ServerPlayer delegates this to movement packets; this body has none.
        doCheckFallDamage(0, deltaY, 0, grounded);
    }

    @Override
    public void die(DamageSource cause) {
        // NeoForge death/drop hooks run synchronously and may call die again.
        if (deathSettled || processingDeath) return;
        processingDeath = true;
        try {
            var reason = getCombatTracker().getDeathMessage().copy();
            var name = getCustomName() == null ? getDisplayName().copy() : getCustomName().copy();
            long time = level().getGameTime();
            super.die(cause);
            // Vanilla sets lastDeathLocation only after the cancellable death hook and drops.
            deathSettled = getLastDeathLocation().isPresent() && isDeadOrDying();
            if (deathSettled) {
                deathDimension = getLastDeathLocation().orElseThrow().dimension().location();
                deathPosition = position();
                deathReason = reason; deathName = name; deathTime = time;
            }
        } finally {
            processingDeath = false;
        }
    }

    void recoverFromPreventedDeath() {
        if (getHealth() <= 0) setHealth(1);
        dead = false;
        super.deathTime = 0;
    }

    PigmeeDeathRecord confirmedDeath(String ownerName) {
        if (!deathSettled || deathPosition == null) throw new IllegalStateException("No confirmed native death");
        return new PigmeeDeathRecord(UUID.randomUUID(), getUUID(), owner, variant, deathDimension,
                deathPosition, deathName, ownerName, deathReason, deathTime);
    }

    void detach() {
        clearControlInput();
        breaking.cancel();
        closeContainer();
        getAdvancements().stopListening();
        getTextFilter().leave();
        if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) PigmeeMekanismOperations.detach(this);
        serverLevel().removePlayerImmediately(this, RemovalReason.UNLOADED_WITH_PLAYER);
    }

    /** No socket, login, keepalive, input packet dispatch, or queued outgoing packets. */
    private static final class LocalListener extends ServerGamePacketListenerImpl {
        LocalListener(PigmeeServerPlayer player) {
            super(player.server, new LocalConnection(), player,
                    CommonListenerCookie.createInitial(player.getGameProfile(), false));
        }

        @Override public void tick() { }
        // Server-owned bodies have no negotiated client payload channels. Native menus still
        // run their synchronizer; the command and remote-view layers supply their snapshots.
        @Override public boolean hasChannel(net.minecraft.resources.ResourceLocation id) { return false; }
        @Override public void send(Packet<?> packet) { send(packet, null); }
        @Override public void send(Packet<?> packet, PacketSendListener listener) {
            if (!player.server.isSameThread() || !player.server.isRunning()) return;
            var manager = PigmeeWorkstationRuntime.existingManager(player.server); if (manager == null) return;
            var dimension = manager.controls().dimensionView((PigmeeServerPlayer) player);
            if (dimension != null) dimension.accept(packet);
            if (packet instanceof net.minecraft.network.protocol.game.ClientboundMapItemDataPacket map) manager.controls().forwardMap((PigmeeServerPlayer) player, map);
            else if (dimension == null) manager.controls().forwardActorSound((PigmeeServerPlayer) player, packet);
            if (!player.isRemoved() && manager.active(player.getUUID()) == player
                    && (packet instanceof net.minecraft.network.protocol.game.ClientboundUpdateMobEffectPacket update && update.getEntityId() == player.getId()
                        || packet instanceof net.minecraft.network.protocol.game.ClientboundRemoveMobEffectPacket removal && removal.entityId() == player.getId())) {
                // Exclude the subject's own sink; foreign effect IDs are ignored by other bodies' sinks.
                player.serverLevel().getChunkSource().broadcast(player, packet);
            }
        }
        @Override public void disconnect(Component reason) { player.discard(); }
        @Override public void disconnect(DisconnectionDetails details) { player.discard(); }
    }

    private static final class LocalConnection extends Connection {
        LocalConnection() { super(PacketFlow.SERVERBOUND); }
        @Override public void send(Packet<?> packet) { }
        @Override public void send(Packet<?> packet, PacketSendListener listener) { }
        @Override public void send(Packet<?> packet, PacketSendListener listener, boolean flush) { }
    }
}
