package com.moakiee.pigmeecraft.network;

import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

public record RitualItemBurstPacket(int entityId, byte stage) {
    public static final byte PIGMEE_CORE = 0;
    public static final byte UNDYING_MODULE = 1;
    public static final byte PHASE_LOCK_MODULE = 2;

    public static void encode(RitualItemBurstPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.entityId);
        buffer.writeByte(packet.stage);
    }

    public static RitualItemBurstPacket decode(FriendlyByteBuf buffer) {
        return new RitualItemBurstPacket(buffer.readVarInt(), buffer.readByte());
    }

    public static void handle(RitualItemBurstPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> RitualItemBurstClientBridge.show(packet)));
        context.setPacketHandled(true);
    }
}
