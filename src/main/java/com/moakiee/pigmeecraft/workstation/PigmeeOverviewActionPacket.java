package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

/** Client-to-server requests from the Pigmee Workstation overview GUI. */
public record PigmeeOverviewActionPacket(int action, UUID actorId) {
    public static final int OPEN = 0;
    public static final int REFRESH = 1;
    public static final int BIND = 2;
    public static final int CONTROL = 3;
    public static final int STOP_AI = 5;
    public static final int RECOVER = 6;
    public static final int UNBIND = 7;
    // Leave the old toggle opcode (4) unused so mixed versions cannot invert a request.
    public static final int PARK = 8;
    public static final int WAKE = 9;

    public static void encode(PigmeeOverviewActionPacket v, FriendlyByteBuf buf) {
        buf.writeVarInt(v.action);
        buf.writeBoolean(v.actorId != null);
        if (v.actorId != null) buf.writeUUID(v.actorId);
    }

    public static PigmeeOverviewActionPacket decode(FriendlyByteBuf buf) {
        int action = buf.readVarInt();
        UUID actorId = buf.readBoolean() ? buf.readUUID() : null;
        return new PigmeeOverviewActionPacket(action, actorId);
    }

    public static void handle(PigmeeOverviewActionPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> {
            ServerPlayer owner = context.getSender();
            if (owner == null) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner);
            if (manager == null) return;
            PigmeeWorkstationOverview.handleAction(owner, manager, packet);
        });
        context.setPacketHandled(true);
    }
}
