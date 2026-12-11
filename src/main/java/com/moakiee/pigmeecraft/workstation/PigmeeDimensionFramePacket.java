package com.moakiee.pigmeecraft.workstation;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.neoforged.neoforge.network.payload.AuxiliaryLightDataPayload;

/** An ordered, bounded native world packet stream inside a workstation lease. */
public record PigmeeDimensionFramePacket(UUID token, int offset, int length, byte[] data) implements CustomPacketPayload {
    public static final Type<PigmeeDimensionFramePacket> TYPE = new Type<>(
            ResourceLocation.parse("pigmeecraft:pigmee_dimension_frame"));
    private static final int PART = PigmeeSnapshotPacket.PART_BYTES;
    private static final int MAX = 16 * 1024 * 1024;
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeDimensionFramePacket> STREAM_CODEC = StreamCodec.ofMember(
            (v, b) -> {
                b.writeUUID(v.token);
                b.writeVarInt(v.offset);
                b.writeVarInt(v.length);
                b.writeByteArray(v.data);
            },
            b -> new PigmeeDimensionFramePacket(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readByteArray(PART)));

    public PigmeeDimensionFramePacket {
        if (length <= 0 || length > MAX || offset < 0 || offset >= length || offset % PART != 0
                || data.length != Math.min(PART, length - offset)) {
            throw new IllegalArgumentException("Invalid Pigmee dimension frame");
        }
    }

    @Override public Type<PigmeeDimensionFramePacket> type() { return TYPE; }

    public static void handle(PigmeeDimensionFramePacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.receiveDimension(packet));
    }

    static void send(ServerPlayer viewer, UUID token, Packet<? super ClientGamePacketListener> packet,
            StreamCodec<ByteBuf, Packet<? super ClientGamePacketListener>> codec) {
        send(viewer, token, 0, bytes -> codec.encode(bytes, packet));
    }

    static void sendAuxiliaryLight(ServerPlayer viewer, UUID token, AuxiliaryLightDataPayload light) {
        send(viewer, token, 1, bytes -> AuxiliaryLightDataPayload.STREAM_CODEC.encode(
                new RegistryFriendlyByteBuf(bytes, viewer.registryAccess(), viewer.connection.getConnectionType()), light));
    }

    private static void send(ServerPlayer viewer, UUID token, int kind, Consumer<ByteBuf> write) {
        var bytes = Unpooled.buffer(256, MAX);
        try {
            bytes.writeByte(kind);
            write.accept(bytes);
            int length = bytes.readableBytes();
            var manager = PigmeeWorkstationRuntime.existingManager(viewer.server);
            if (manager != null) { var actor = manager.controls().actorForToken(viewer, token); if (actor != null) actor.performance.sync(length); }
            for (int offset = 0; bytes.isReadable(); offset += PART) {
                byte[] part = new byte[Math.min(PART, bytes.readableBytes())];
                bytes.readBytes(part);
                PacketDistributor.sendToPlayer(viewer, new PigmeeDimensionFramePacket(token, offset, length, part));
            }
        } finally {
            bytes.release();
        }
    }

    static boolean isAudio(Packet<?> packet) {
        return packet instanceof ClientboundSoundPacket || packet instanceof ClientboundSoundEntityPacket
                || packet instanceof ClientboundStopSoundPacket
                || packet instanceof ClientboundLevelEventPacket event && !event.isGlobalEvent();
    }

    static boolean forwards(Packet<?> packet) {
        return isAudio(packet)
                || packet instanceof ClientboundAddEntityPacket || packet instanceof ClientboundRemoveEntitiesPacket
                || packet instanceof ClientboundMoveEntityPacket || packet instanceof ClientboundTeleportEntityPacket
                || packet instanceof ClientboundRotateHeadPacket || packet instanceof ClientboundSetEntityMotionPacket
                || packet instanceof ClientboundSetEntityDataPacket || packet instanceof ClientboundSetEquipmentPacket
                || packet instanceof ClientboundUpdateAttributesPacket || packet instanceof ClientboundUpdateMobEffectPacket
                || packet instanceof ClientboundRemoveMobEffectPacket || packet instanceof ClientboundDamageEventPacket
                || packet instanceof ClientboundHurtAnimationPacket || packet instanceof ClientboundAnimatePacket
                || packet instanceof ClientboundSetPassengersPacket || packet instanceof ClientboundSetEntityLinkPacket
                || packet instanceof ClientboundLevelChunkWithLightPacket || packet instanceof ClientboundForgetLevelChunkPacket
                || packet instanceof ClientboundSetChunkCacheCenterPacket || packet instanceof ClientboundLightUpdatePacket
                || packet instanceof ClientboundBlockUpdatePacket || packet instanceof ClientboundSectionBlocksUpdatePacket
                || packet instanceof ClientboundBlockEntityDataPacket || packet instanceof ClientboundBlockEventPacket
                || packet instanceof ClientboundBlockDestructionPacket || packet instanceof ClientboundChunksBiomesPacket
                || packet instanceof ClientboundSetTimePacket || packet instanceof ClientboundInitializeBorderPacket
                || packet instanceof ClientboundSetBorderCenterPacket || packet instanceof ClientboundSetBorderSizePacket
                || packet instanceof ClientboundSetBorderLerpSizePacket || isWeather(packet);
    }

    private static boolean isWeather(Packet<?> packet) {
        if (!(packet instanceof ClientboundGameEventPacket event)) return false;
        var type = event.getEvent();
        return type == ClientboundGameEventPacket.RAIN_LEVEL_CHANGE || type == ClientboundGameEventPacket.THUNDER_LEVEL_CHANGE
                || type == ClientboundGameEventPacket.START_RAINING || type == ClientboundGameEventPacket.STOP_RAINING;
    }

    public static Packet<? super ClientGamePacketListener> decode(ByteBuf bytes,
            StreamCodec<ByteBuf, Packet<? super ClientGamePacketListener>> codec) {
        var packet = codec.decode(bytes);
        if (bytes.isReadable() || !forwards(packet)) {
            throw new io.netty.handler.codec.DecoderException("Invalid packet in Pigmee dimension view");
        }
        return packet;
    }
}
