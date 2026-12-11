package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Acknowledges a click against an already delivered, unchanged native menu. */
public record PigmeeMenuReplyPacket(UUID token, UUID menuToken, int revision, int sequence, int status) {
    public PigmeeMenuReplyPacket {
        if (revision < 0 || sequence < 0 || status < PigmeeMenuStatePacket.ACCEPTED || status > PigmeeMenuStatePacket.REJECTED)
            throw new IllegalArgumentException("Invalid Pigmee menu reply");
    }

    public static void encode(PigmeeMenuReplyPacket v, FriendlyByteBuf b) {
        b.writeUUID(v.token);
        b.writeUUID(v.menuToken);
        b.writeVarInt(v.revision);
        b.writeVarInt(v.sequence);
        b.writeByte(v.status);
    }

    public static PigmeeMenuReplyPacket decode(FriendlyByteBuf b) {
        var token = b.readUUID(); var menu = b.readUUID(); int revision = b.readVarInt(), sequence = b.readVarInt(), status = b.readUnsignedByte();
        try { return new PigmeeMenuReplyPacket(token, menu, revision, sequence, status); }
        catch (IllegalArgumentException failure) { throw new io.netty.handler.codec.DecoderException("Invalid Pigmee menu reply", failure); }
    }

    public PigmeeMenuStatePacket apply(PigmeeMenuStatePacket current) {
        if (current == null || !current.visible() || !token.equals(current.token()) || !menuToken.equals(current.menuToken())
                || revision != current.revision()) return null;
        return new PigmeeMenuStatePacket(token, menuToken, true, revision, sequence, status, current.title(), current.slots(), current.carried());
    }

    public static void handle(PigmeeMenuReplyPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.receiveMenuReply(packet)));
        context.setPacketHandled(true);
    }
}
