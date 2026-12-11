package com.moakiee.pigmeecraft.workstation;

import io.netty.buffer.ByteBuf;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Supplies the actor's native tracking stream to the detached client world. */
public final class PigmeeCrossDimensionView {
    private final PigmeeControlLeases.Lease lease;
    private final ServerLevel level;
    private final Set<Long> sent = new HashSet<>();
    private StreamCodec<ByteBuf, Packet<? super ClientGamePacketListener>> codec;
    private ChunkPos center;
    private Vec3 lastPosition;
    private float lastYaw, lastPitch;
    private boolean lastGround;
    private RuntimeException streamFailure;

    PigmeeCrossDimensionView(PigmeeControlLeases.Lease lease) {
        this.lease = lease;
        level = lease.actor.serverLevel();
    }

    static boolean supported(ServerPlayer owner) {
        return PigmeeRemoteView.enabled() && owner.connection != null
                && owner.connection.hasChannel(PigmeeDimensionViewPacket.TYPE.id())
                && owner.connection.hasChannel(PigmeeDimensionFramePacket.TYPE.id());
    }

    void open() {
        var actor = lease.actor;
        center = actor.chunkPosition();
        codec = GameProtocols.CLIENTBOUND_TEMPLATE.bind(buf -> new RegistryFriendlyByteBuf(buf, level.registryAccess(),
                lease.controller.connection.getConnectionType())).codec();
        PacketDistributor.sendToPlayer(lease.controller, new PigmeeDimensionViewPacket(lease.token, level.dimension().location(),
                level.dimensionTypeRegistration().unwrapKey().orElseThrow().location(), BiomeManager.obfuscateSeed(level.getSeed()),
                level.isFlat(), level.isDebug(), center.x, center.z));
        identity(actor);
        send(new ClientboundAddEntityPacket(actor.getId(), actor.getUUID(), actor.getX(), actor.getY(), actor.getZ(),
                actor.getXRot(), actor.getYRot(), actor.getType(), 0, actor.getDeltaMovement(), actor.getYHeadRot()));
        var values = actor.getEntityData().getNonDefaultValues();
        if (values != null) send(new ClientboundSetEntityDataPacket(actor.getId(), values));
        send(new ClientboundUpdateAttributesPacket(actor.getId(), actor.getAttributes().getSyncableAttributes()));
        for (var effect : actor.getActiveEffects()) send(new ClientboundUpdateMobEffectPacket(actor.getId(), effect, false));
        send(new ClientboundInitializeBorderPacket(level.getWorldBorder()));
        sendEnvironment();
        tick();
    }

    void tick() {
        if (streamFailure != null) throw streamFailure;
        if (codec == null) return;
        var actor = lease.actor;
        var map = level.getChunkSource().chunkMap;
        var next = actor.chunkPosition();
        boolean movedWindow = !next.equals(center);
        if (movedWindow) {
            for (long key : Set.copyOf(sent)) {
                if (inside(next, ChunkPos.getX(key), ChunkPos.getZ(key))) continue;
                sent.remove(key);
                send(new ClientboundForgetLevelChunkPacket(new ChunkPos(key)));
            }
            center = next;
            send(new ClientboundSetChunkCacheCenterPacket(center.x, center.z));
        }
        int budget = 2;
        for (int ring = 0; ring <= PigmeeRemoteView.RADIUS && budget > 0; ring++) {
            for (int dx = -ring; dx <= ring && budget > 0; dx++) {
                for (int dz = -ring; dz <= ring && budget > 0; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    long key = ChunkPos.asLong(center.x + dx, center.z + dz);
                    if (sent.contains(key)) continue;
                    var chunk = map.getChunkToSend(key);
                    if (chunk == null) continue;
                    forward(chunk.getAuxLightManager(chunk.getPos()).sendLightDataTo(
                            new ClientboundLevelChunkWithLightPacket(chunk, level.getLightEngine(), null, null)));
                    sent.add(key);
                    budget--;
                }
            }
        }
        if (movedWindow || budget < 2) map.move(actor);
        if (codec == null) return;
        if (!Objects.equals(lastPosition, actor.position()) || lastYaw != actor.getYRot()
                || lastPitch != actor.getXRot() || lastGround != actor.onGround()) {
            lastPosition = actor.position();
            lastYaw = actor.getYRot();
            lastPitch = actor.getXRot();
            lastGround = actor.onGround();
            send(new ClientboundTeleportEntityPacket(actor));
        }
        if (level.getGameTime() % 20 == 0) sendEnvironment();
    }

    private void sendEnvironment() {
        send(new ClientboundSetTimePacket(level.getGameTime(), level.getDayTime(),
                level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DAYLIGHT)));
        send(new ClientboundGameEventPacket(level.isRaining() ? ClientboundGameEventPacket.START_RAINING
                : ClientboundGameEventPacket.STOP_RAINING, 0));
        send(new ClientboundGameEventPacket(ClientboundGameEventPacket.RAIN_LEVEL_CHANGE, level.getRainLevel(1)));
        send(new ClientboundGameEventPacket(ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE, level.getThunderLevel(1)));
    }

    private static boolean inside(ChunkPos center, int x, int z) {
        return Math.abs((long) center.x - x) <= PigmeeRemoteView.RADIUS
                && Math.abs((long) center.z - z) <= PigmeeRemoteView.RADIUS;
    }

    void close() {
        sent.clear();
        codec = null;
        if (lease.actor.serverLevel() == level && !lease.actor.isRemoved()) level.getChunkSource().chunkMap.move(lease.actor);
    }

    void accept(Packet<?> packet) {
        if (codec == null || streamFailure != null) return;
        if (packet instanceof ClientboundSetChunkCacheCenterPacket || packet instanceof ClientboundForgetLevelChunkPacket) return;
        if (PigmeeDimensionFramePacket.isAudio(packet) && !lease.ready()) return;
        try { forward(packet); }
        catch (RuntimeException failure) { streamFailure = failure; }
    }

    private void forward(Packet<?> packet) {
        if (packet instanceof ClientboundBundlePacket bundle) {
            for (var child : bundle.subPackets()) forward(child);
        } else if (packet instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket custom
                && custom.payload() instanceof net.neoforged.neoforge.network.payload.AuxiliaryLightDataPayload light) {
            PigmeeDimensionFramePacket.sendAuxiliaryLight(lease.controller, lease.token, light);
        } else if (PigmeeDimensionFramePacket.forwards(packet)) {
            if (packet instanceof ClientboundAddEntityPacket add && level.getEntity(add.getId()) instanceof PigmeeServerPlayer actor) {
                identity(actor);
            }
            @SuppressWarnings("unchecked")
            var world = (Packet<? super ClientGamePacketListener>) packet;
            send(world);
        }
    }

    private void identity(PigmeeServerPlayer actor) {
        PacketDistributor.sendToPlayer(lease.controller, new PigmeeIdentityPacket(actor.getUUID(), actor.variant().ordinal()));
    }

    private void send(Packet<? super ClientGamePacketListener> packet) {
        var current = codec;
        if (current != null) PigmeeDimensionFramePacket.send(lease.controller, lease.token, packet, current);
    }

    boolean tracks(int x, int z) {
        return codec != null && lease.actor.serverLevel() == level && lease.levelsUnchanged()
                && sent.contains(ChunkPos.asLong(x, z));
    }

    public static boolean watches(ServerPlayer viewer, int x, int z) {
        if (!(viewer instanceof PigmeeServerPlayer actor)) return false;
        var manager = PigmeeWorkstationRuntime.existingManager(actor.server);
        var view = manager == null ? null : manager.controls().dimensionView(actor);
        return view != null && view.tracks(x, z);
    }
}
