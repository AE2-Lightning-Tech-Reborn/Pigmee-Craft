package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PigmeeCommandReplyPacket(UUID correlation, String json) implements CustomPacketPayload {
    public static final Type<PigmeeCommandReplyPacket> TYPE = new Type<>(ResourceLocation.parse("pigmeecraft:pigmee_command_reply"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeCommandReplyPacket> STREAM_CODEC = StreamCodec.ofMember(
            (packet, buffer) -> { buffer.writeUUID(packet.correlation); buffer.writeUtf(packet.json, 32768); }, buffer -> new PigmeeCommandReplyPacket(buffer.readUUID(), buffer.readUtf(32768)));
    @Override public Type<PigmeeCommandReplyPacket> type() { return TYPE; }
    public static void handle(PigmeeCommandReplyPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.moakiee.pigmeecraft.client.workstation.PigmeeClientHttpGateway.receive(packet));
    }
}
