package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client-to-server requests from the Pigmee Workstation overview GUI. */
public record PigmeeOverviewActionPacket(int action, UUID actorId) implements CustomPacketPayload {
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

    public static final Type<PigmeeOverviewActionPacket> TYPE =
            new Type<>(ResourceLocation.parse("pigmeecraft:pigmee_overview_action"));

    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeOverviewActionPacket> STREAM_CODEC =
            StreamCodec.ofMember(PigmeeOverviewActionPacket::write, PigmeeOverviewActionPacket::read);

    private void write(RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(action);
        buf.writeBoolean(actorId != null);
        if (actorId != null) buf.writeUUID(actorId);
    }

    private static PigmeeOverviewActionPacket read(RegistryFriendlyByteBuf buf) {
        int action = buf.readVarInt();
        UUID actorId = buf.readBoolean() ? buf.readUUID() : null;
        return new PigmeeOverviewActionPacket(action, actorId);
    }

    @Override
    public Type<PigmeeOverviewActionPacket> type() {
        return TYPE;
    }

    public static void handle(PigmeeOverviewActionPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer owner)) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner);
            if (manager == null) return;
            PigmeeWorkstationOverview.handleAction(owner, manager, packet);
        });
    }
}
