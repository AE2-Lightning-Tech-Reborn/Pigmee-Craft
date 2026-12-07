package com.moakiee.pigmeecraft.workstation;

import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public record PigmeeMenuClickPacket(UUID token, UUID menuToken, int revision, int sequence, int slot, int button, int clickType) implements CustomPacketPayload {
    public static final Type<PigmeeMenuClickPacket> TYPE = new Type<>(ResourceLocation.parse("pigmeecraft:pigmee_menu_click"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeMenuClickPacket> STREAM_CODEC = StreamCodec.ofMember(
            (v, b) -> { b.writeUUID(v.token); b.writeUUID(v.menuToken); b.writeVarInt(v.revision); b.writeVarInt(v.sequence); b.writeVarInt(v.slot); b.writeVarInt(v.button); b.writeVarInt(v.clickType); },
            b -> new PigmeeMenuClickPacket(b.readUUID(), b.readUUID(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()));
    @Override public Type<PigmeeMenuClickPacket> type() { return TYPE; }
    public static void handle(PigmeeMenuClickPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (PigmeeWorkstationRuntime.enabled() && context.player() instanceof ServerPlayer owner && !owner.isFakePlayer())
                PigmeeWorkstationRuntime.manager(owner.server).controls().menuClick(owner, packet);
        });
    }
}
