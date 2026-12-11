package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeMenuClickPacket(UUID token, UUID menuToken, int revision, int sequence, int slot, int button, int clickType) {
    public static void encode(PigmeeMenuClickPacket v, FriendlyByteBuf b) {
        b.writeUUID(v.token);
        b.writeUUID(v.menuToken);
        b.writeVarInt(v.revision);
        b.writeVarInt(v.sequence);
        b.writeVarInt(v.slot);
        b.writeVarInt(v.button);
        b.writeVarInt(v.clickType);
    }

    public static PigmeeMenuClickPacket decode(FriendlyByteBuf b) {
        return new PigmeeMenuClickPacket(b.readUUID(), b.readUUID(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt());
    }

    public static void handle(PigmeeMenuClickPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer owner = context.getSender();
            if (owner == null) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner);
            if (manager != null) manager.controls().menuClick(owner, packet);
        });
        context.setPacketHandled(true);
    }
}
