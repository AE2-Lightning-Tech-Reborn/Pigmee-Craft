package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Server-authored visual identity only. Never grants ownership or control. */
public record PigmeeIdentityPacket(UUID id, int variant) {
    public static void encode(PigmeeIdentityPacket packet, FriendlyByteBuf buffer) {
        buffer.writeUUID(packet.id);
        buffer.writeVarInt(packet.variant);
    }

    public static PigmeeIdentityPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeIdentityPacket(buffer.readUUID(), buffer.readVarInt());
    }

    public static void handle(PigmeeIdentityPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeClientIdentity.accept(packet)));
        context.setPacketHandled(true);
    }
}
