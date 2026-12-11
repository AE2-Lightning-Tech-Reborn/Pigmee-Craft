package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeControlActionPacket(UUID token, int sequence, int action, int slot, float yaw, float pitch) {
    public static final int TOGGLE_FLIGHT = 15;
    public static final int OPEN_CURIOS = 16;

    public static void encode(PigmeeControlActionPacket v, FriendlyByteBuf b) {
        b.writeUUID(v.token);
        b.writeVarInt(v.sequence);
        b.writeVarInt(v.action);
        b.writeVarInt(v.slot);
        b.writeFloat(v.yaw);
        b.writeFloat(v.pitch);
    }

    public static PigmeeControlActionPacket decode(FriendlyByteBuf b) {
        return new PigmeeControlActionPacket(b.readUUID(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readFloat(), b.readFloat());
    }

    public static void handle(PigmeeControlActionPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer owner = context.getSender();
            if (owner == null) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner);
            if (manager == null) return;
            manager.controls().action(owner, packet.token, packet.sequence,
                    packet.action, packet.slot, packet.yaw, packet.pitch);
        });
        context.setPacketHandled(true);
    }
}
