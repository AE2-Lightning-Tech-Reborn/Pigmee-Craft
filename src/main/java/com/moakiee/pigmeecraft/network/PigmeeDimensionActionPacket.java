package com.moakiee.pigmeecraft.network;

import com.moakiee.pigmeecraft.menu.PigmeeDimensionMenu;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

public record PigmeeDimensionActionPacket(int containerId, int action, int dimensionId,
        String name, com.moakiee.pigmeecraft.dimension.PigmeeDimensionKind kind, int frame, int center, int fill, boolean shared, String target, byte role, byte[] pattern) {
    public PigmeeDimensionActionPacket { pattern = pattern.clone(); }
    @Override public byte[] pattern() { return pattern.clone(); }
    public static final int CREATE = 0, BIND = 1, ENTER = 2, CONFIGURE = 3, MEMBER = 4;

    public static void encode(PigmeeDimensionActionPacket packet, FriendlyByteBuf buffer) {
        buffer.writeVarInt(packet.containerId);
        buffer.writeVarInt(packet.action);
        buffer.writeVarInt(packet.dimensionId);
        buffer.writeUtf(packet.name, 24);
        buffer.writeEnum(packet.kind);
        buffer.writeVarInt(packet.frame);
        buffer.writeVarInt(packet.center);
        buffer.writeVarInt(packet.fill);
        buffer.writeBoolean(packet.shared);
        buffer.writeUtf(packet.target, 36);
        buffer.writeByte(packet.role);
        buffer.writeByteArray(packet.pattern);
    }

    public static PigmeeDimensionActionPacket decode(FriendlyByteBuf buffer) {
        return new PigmeeDimensionActionPacket(buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                buffer.readUtf(24), buffer.readEnum(com.moakiee.pigmeecraft.dimension.PigmeeDimensionKind.class),
                buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                buffer.readUtf(36), buffer.readByte(), buffer.readByteArray(256));
    }

    public static void handle(PigmeeDimensionActionPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        ServerPlayer player = context.getSender();
        if (player != null) context.enqueueWork(() -> {
            if (player.containerMenu instanceof PigmeeDimensionMenu menu) menu.handle(player, packet);
        });
        context.setPacketHandled(true);
    }
}
