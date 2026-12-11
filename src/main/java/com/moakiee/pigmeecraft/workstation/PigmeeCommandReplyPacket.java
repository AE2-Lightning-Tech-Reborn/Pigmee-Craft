package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeCommandReplyPacket(UUID correlation, String json) {
    public static void encode(PigmeeCommandReplyPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUUID(packet.correlation);
        buffer.writeUtf(packet.json, 32768);
    }

    public static PigmeeCommandReplyPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeCommandReplyPacket(buffer.readUUID(), buffer.readUtf(32768));
    }

    public static void handle(PigmeeCommandReplyPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeClientHttpGateway.receive(packet)));
        context.setPacketHandled(true);
    }
}
