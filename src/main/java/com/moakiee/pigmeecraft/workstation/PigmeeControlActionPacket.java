package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeControlActionPacket(UUID token, int sequence, int action, int slot, float yaw, float pitch) {
    public static void encode(PigmeeControlActionPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUUID(packet.token);
        buffer.writeVarInt(packet.sequence);
        buffer.writeVarInt(packet.action);
        buffer.writeVarInt(packet.slot);
        buffer.writeFloat(packet.yaw);
        buffer.writeFloat(packet.pitch);
    }

    public static PigmeeControlActionPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeControlActionPacket(buffer.readUUID(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readVarInt(), buffer.readFloat(), buffer.readFloat());
    }

    public static void handle(PigmeeControlActionPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        ServerPlayer owner = context.getSender();
        if (owner != null) context.enqueueWork(() -> {
            if (!PigmeeWorkstationRuntime.enabled() || PigmeePlayers.isFake(owner)) return;
            PigmeeWorkstationRuntime.manager(owner.server).controls().action(owner, packet.token,
                    packet.sequence, packet.action, packet.slot, packet.yaw, packet.pitch);
        });
        context.setPacketHandled(true);
    }
}
