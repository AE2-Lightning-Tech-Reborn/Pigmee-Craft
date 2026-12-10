package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Opens a separate client world for the current control lease. */
public record PigmeeDimensionViewPacket(UUID token, ResourceLocation dimension, ResourceLocation dimensionType,
        long biomeSeed, boolean flat, boolean debug, int chunkX, int chunkZ) implements CustomPacketPayload {
    public static final Type<PigmeeDimensionViewPacket> TYPE = new Type<>(
            ResourceLocation.parse("pigmeecraft:pigmee_dimension_view"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeDimensionViewPacket> STREAM_CODEC = StreamCodec.ofMember(
            (v, b) -> {
                b.writeUUID(v.token);
                b.writeResourceLocation(v.dimension);
                b.writeResourceLocation(v.dimensionType);
                b.writeLong(v.biomeSeed);
                b.writeBoolean(v.flat);
                b.writeBoolean(v.debug);
                b.writeInt(v.chunkX);
                b.writeInt(v.chunkZ);
            },
            b -> new PigmeeDimensionViewPacket(b.readUUID(), b.readResourceLocation(), b.readResourceLocation(),
                    b.readLong(), b.readBoolean(), b.readBoolean(), b.readInt(), b.readInt()));

    @Override public Type<PigmeeDimensionViewPacket> type() { return TYPE; }

    public static void handle(PigmeeDimensionViewPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.moakiee.pigmeecraft.client.workstation.PigmeeControlScreen.openDimension(packet));
    }
}
