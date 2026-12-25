package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PigmeeCommandPacket(UUID correlation, String json) implements CustomPacketPayload {
    public static final Type<PigmeeCommandPacket> TYPE = new Type<>(ResourceLocation.parse("pigmeecraft:pigmee_command"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeCommandPacket> STREAM_CODEC = StreamCodec.ofMember(
            (packet, buffer) -> { buffer.writeUUID(packet.correlation); buffer.writeUtf(packet.json, 8192); }, buffer -> new PigmeeCommandPacket(buffer.readUUID(), buffer.readUtf(8192)));
    @Override public Type<PigmeeCommandPacket> type() { return TYPE; }
    public static void handle(PigmeeCommandPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer owner)) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner); if (manager == null) return;
            com.google.gson.JsonObject request;
            try { request = PigmeeHttpEndpoint.parse(packet.json); }
            catch (RuntimeException invalid) { context.reply(new PigmeeCommandReplyPacket(packet.correlation, PigmeeCommandDispatcher.result("INVALID_REQUEST").toString())); return; }
            var sourceLevel = owner.level();
            java.util.function.BooleanSupplier connected = () -> owner.level() == sourceLevel && owner.isAlive()
                    && owner.server.getPlayerList().getPlayer(owner.getUUID()) == owner && owner.connection.isAcceptingMessages();
            var controller = PigmeeCommandSource.clientController(owner.connection);
            var source = new PigmeeCommandSource(owner.getUUID(), controller, "client", java.util.Set.of(), java.util.Set.of(), false, connected);
            manager.commands().openClient(source);
            manager.commandQueue().submit(source, request, connected)
                    .thenAccept(response -> { if (owner.server.isSameThread() && owner.server.isRunning() && owner.connection.isAcceptingMessages()) context.reply(new PigmeeCommandReplyPacket(packet.correlation, response.toString())); });
        });
    }
}
