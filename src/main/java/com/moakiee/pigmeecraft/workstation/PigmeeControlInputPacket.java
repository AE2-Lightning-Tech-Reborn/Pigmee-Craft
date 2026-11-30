package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeControlInputPacket(UUID token, int sequence, int flags, float yaw, float pitch, boolean release) {
    public static void encode(PigmeeControlInputPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUUID(packet.token);
        buffer.writeVarInt(packet.sequence);
        buffer.writeVarInt(packet.flags);
        buffer.writeFloat(packet.yaw);
        buffer.writeFloat(packet.pitch);
        buffer.writeBoolean(packet.release);
    }

    public static PigmeeControlInputPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeControlInputPacket(buffer.readUUID(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readFloat(), buffer.readFloat(), buffer.readBoolean());
    }

    public static void handle(PigmeeControlInputPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        ServerPlayer owner = context.getSender();
        if (owner != null) context.enqueueWork(() -> {
            if (!PigmeeWorkstationRuntime.enabled() || PigmeePlayers.isFake(owner)) return;
            var leases = PigmeeWorkstationRuntime.manager(owner.server).controls();
            if (packet.release) leases.release(owner, packet.token);
            else leases.input(owner, packet.token, packet.sequence, packet.flags, packet.yaw, packet.pitch);
        });
        context.setPacketHandled(true);
    }
}
