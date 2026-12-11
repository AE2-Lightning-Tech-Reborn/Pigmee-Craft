package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Client acknowledgement once actor state, inventory and required chunks have synced. */
public record PigmeeControlReadyPacket(UUID token) {
    public static void encode(PigmeeControlReadyPacket v, FriendlyByteBuf b) {
        b.writeUUID(v.token);
    }

    public static PigmeeControlReadyPacket decode(FriendlyByteBuf b) {
        return new PigmeeControlReadyPacket(b.readUUID());
    }

    public static void handle(PigmeeControlReadyPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer owner = context.getSender();
            if (owner == null) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner);
            if (manager != null) manager.controls().confirmReady(owner, packet.token);
        });
        context.setPacketHandled(true);
    }
}
