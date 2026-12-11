package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeControlInputPacket(UUID token, int sequence, int flags, float yaw, float pitch, boolean release) {
    public static void encode(PigmeeControlInputPacket v, FriendlyByteBuf b) {
        b.writeUUID(v.token);
        b.writeVarInt(v.sequence);
        b.writeVarInt(v.flags);
        b.writeFloat(v.yaw);
        b.writeFloat(v.pitch);
        b.writeBoolean(v.release);
    }

    public static PigmeeControlInputPacket decode(FriendlyByteBuf b) {
        return new PigmeeControlInputPacket(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readFloat(), b.readFloat(), b.readBoolean());
    }

    public static void handle(PigmeeControlInputPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer owner = context.getSender();
            if (owner == null) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner);
            if (manager == null) return;
            var leases = manager.controls();
            if (packet.release) leases.release(owner, packet.token);
            else leases.input(owner, packet.token, packet.sequence, packet.flags, packet.yaw, packet.pitch);
        });
        context.setPacketHandled(true);
    }
}
