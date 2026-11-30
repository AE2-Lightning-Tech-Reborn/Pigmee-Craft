package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import com.moakiee.pigmeecraft.client.workstation.PigmeeRemoteChunkCache;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Server-chosen cache window; no coordinates or chunk requests are accepted from clients. */
public record PigmeeRemoteViewPacket(UUID token, boolean active, int x, int z) {
    public static void encode(PigmeeRemoteViewPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUUID(packet.token);
        buffer.writeBoolean(packet.active);
        buffer.writeInt(packet.x);
        buffer.writeInt(packet.z);
    }

    public static PigmeeRemoteViewPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeRemoteViewPacket(buffer.readUUID(), buffer.readBoolean(), buffer.readInt(), buffer.readInt());
    }

    public static void handle(PigmeeRemoteViewPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> PigmeeRemoteChunkCache.receive(packet)));
        context.setPacketHandled(true);
    }
}
