package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Opens a separate client world for the current control lease. */
public record PigmeeDimensionViewPacket(UUID token, ResourceLocation dimension, ResourceLocation dimensionType,
        long biomeSeed, boolean flat, boolean debug, int chunkX, int chunkZ) {
    public static void encode(PigmeeDimensionViewPacket v, FriendlyByteBuf b) {
        b.writeUUID(v.token);
        b.writeResourceLocation(v.dimension);
        b.writeResourceLocation(v.dimensionType);
        b.writeLong(v.biomeSeed);
        b.writeBoolean(v.flat);
        b.writeBoolean(v.debug);
        b.writeInt(v.chunkX);
        b.writeInt(v.chunkZ);
    }

    public static PigmeeDimensionViewPacket decode(FriendlyByteBuf b) {
        return new PigmeeDimensionViewPacket(b.readUUID(), b.readResourceLocation(), b.readResourceLocation(),
                b.readLong(), b.readBoolean(), b.readBoolean(), b.readInt(), b.readInt());
    }

    public static void handle(PigmeeDimensionViewPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.openDimension(packet)));
        context.setPacketHandled(true);
    }
}
