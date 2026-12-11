package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Client acknowledgement once actor state, inventory and required chunks have synced. */
public record PigmeeControlReadyPacket(UUID token) implements CustomPacketPayload {
    public static final Type<PigmeeControlReadyPacket> TYPE = new Type<>(ResourceLocation.parse("pigmeecraft:pigmee_control_ready"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeControlReadyPacket> STREAM_CODEC = StreamCodec.ofMember(
            (v, b) -> b.writeUUID(v.token),
            b -> new PigmeeControlReadyPacket(b.readUUID()));

    @Override public Type<PigmeeControlReadyPacket> type() { return TYPE; }

    public static void handle(PigmeeControlReadyPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer owner)) return;
            var manager = PigmeeWorkstationRuntime.packetManager(owner);
            if (manager != null) manager.controls().confirmReady(owner, packet.token);
        });
    }
}
