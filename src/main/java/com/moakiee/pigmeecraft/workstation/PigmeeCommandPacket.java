package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.network.PigmeeNetwork;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeCommandPacket(UUID correlation, String json) {
    public static void encode(PigmeeCommandPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUUID(packet.correlation);
        buffer.writeUtf(packet.json, 8192);
    }

    public static PigmeeCommandPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeCommandPacket(buffer.readUUID(), buffer.readUtf(8192));
    }

    public static void handle(PigmeeCommandPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer owner = context.getSender();
            if (owner == null) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner); if (manager == null) return;
            com.google.gson.JsonObject request;
            try { request = PigmeeHttpEndpoint.parse(packet.json); }
            catch (RuntimeException invalid) {
                PigmeeNetwork.sendToPlayer(owner, new PigmeeCommandReplyPacket(packet.correlation, PigmeeCommandDispatcher.result("INVALID_REQUEST").toString()));
                return;
            }
            var sourceLevel = owner.level();
            java.util.function.BooleanSupplier connected = () -> owner.level() == sourceLevel && owner.isAlive()
                    && owner.server.getPlayerList().getPlayer(owner.getUUID()) == owner && owner.connection.isAcceptingMessages();
            var controller = PigmeeCommandSource.clientController(owner.connection);
            var source = new PigmeeCommandSource(owner.getUUID(), controller, "client", java.util.Set.of(), java.util.Set.of(), false, connected);
            manager.commandQueue().submit(source, request, connected)
                    .thenAccept(response -> {
                        if (owner.server.isSameThread() && owner.server.isRunning() && owner.connection.isAcceptingMessages()) {
                            PigmeeNetwork.sendToPlayer(owner, new PigmeeCommandReplyPacket(packet.correlation, response.toString()));
                        }
                    });
        });
        context.setPacketHandled(true);
    }
}
