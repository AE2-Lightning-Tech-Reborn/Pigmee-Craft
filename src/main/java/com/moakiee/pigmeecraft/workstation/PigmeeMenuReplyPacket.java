package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Acknowledges a click against an already delivered, unchanged native menu. */
public record PigmeeMenuReplyPacket(UUID token, UUID menuToken, int revision, int sequence, int status) implements CustomPacketPayload {
    public static final Type<PigmeeMenuReplyPacket> TYPE = new Type<>(ResourceLocation.parse("pigmeecraft:pigmee_menu_reply"));
    public PigmeeMenuReplyPacket {
        if (revision < 0 || sequence < 0 || status < PigmeeMenuStatePacket.ACCEPTED || status > PigmeeMenuStatePacket.REJECTED)
            throw new IllegalArgumentException("Invalid Pigmee menu reply");
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeMenuReplyPacket> STREAM_CODEC = StreamCodec.ofMember(
            (v, b) -> { b.writeUUID(v.token); b.writeUUID(v.menuToken); b.writeVarInt(v.revision); b.writeVarInt(v.sequence); b.writeByte(v.status); },
            b -> {
                var token = b.readUUID(); var menu = b.readUUID(); int revision = b.readVarInt(), sequence = b.readVarInt(), status = b.readUnsignedByte();
                try { return new PigmeeMenuReplyPacket(token, menu, revision, sequence, status); }
                catch (IllegalArgumentException failure) { throw new io.netty.handler.codec.DecoderException("Invalid Pigmee menu reply", failure); }
            });
    @Override public Type<PigmeeMenuReplyPacket> type() { return TYPE; }
    public PigmeeMenuStatePacket apply(PigmeeMenuStatePacket current) {
        if (current == null || !current.visible() || !token.equals(current.token()) || !menuToken.equals(current.menuToken())
                || revision != current.revision()) return null;
        return new PigmeeMenuStatePacket(token, menuToken, true, revision, sequence, status, current.title(), current.slots(), current.carried());
    }
    public static void handle(PigmeeMenuReplyPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.receiveMenuReply(packet));
    }
}
