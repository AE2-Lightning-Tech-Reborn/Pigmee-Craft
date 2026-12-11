package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.network.PigmeeNetwork;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.network.ConnectionProtocol;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** An ordered, bounded native world packet stream inside a workstation lease. */
public record PigmeeDimensionFramePacket(UUID token, int offset, int length, byte[] data) {
    private static final int PART = PigmeeSnapshotPacket.PART_BYTES;
    private static final int MAX = 16 * 1024 * 1024;

    public PigmeeDimensionFramePacket {
        if (length <= 0 || length > MAX || offset < 0 || offset >= length || offset % PART != 0
                || data.length != Math.min(PART, length - offset)) {
            throw new IllegalArgumentException("Invalid Pigmee dimension frame");
        }
    }

    public static void encode(PigmeeDimensionFramePacket v, FriendlyByteBuf b) {
        b.writeUUID(v.token);
        b.writeVarInt(v.offset);
        b.writeVarInt(v.length);
        b.writeByteArray(v.data);
    }

    public static PigmeeDimensionFramePacket decode(FriendlyByteBuf b) {
        return new PigmeeDimensionFramePacket(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readByteArray(PART));
    }

    public static void handle(PigmeeDimensionFramePacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.receiveDimension(packet)));
        context.setPacketHandled(true);
    }

    static void send(ServerPlayer viewer, UUID token, Packet<? super ClientGamePacketListener> packet) {
        Integer packetId = ConnectionProtocol.PLAY.getPacketId(PacketFlow.CLIENTBOUND, packet);
        if (packetId == null || packetId < 0) return;
        send(viewer, token, 0, bytes -> {
            FriendlyByteBuf buf = new FriendlyByteBuf(bytes);
            buf.writeVarInt(packetId);
            packet.write(buf);
        });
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
                PigmeeNetwork.sendToPlayer(viewer, new PigmeeDimensionFramePacket(token, offset, length, part));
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
                || packet instanceof ClientboundAddEntityPacket || packet instanceof ClientboundAddPlayerPacket || packet instanceof ClientboundRemoveEntitiesPacket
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

    @SuppressWarnings("unchecked")
    public static Packet<ClientGamePacketListener> decodePacket(ByteBuf bytes) {
        FriendlyByteBuf buf = new FriendlyByteBuf(bytes);
        int packetId = buf.readVarInt();
        Packet<?> packet = ConnectionProtocol.PLAY.createPacket(PacketFlow.CLIENTBOUND, packetId, buf);
        if (packet == null || bytes.isReadable() || !forwards(packet)) {
            throw new io.netty.handler.codec.DecoderException("Invalid packet in Pigmee dimension view");
        }
        return (Packet<ClientGamePacketListener>) packet;
    }
}
