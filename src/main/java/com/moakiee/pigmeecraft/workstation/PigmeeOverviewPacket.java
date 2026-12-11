package com.moakiee.pigmeecraft.workstation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.handling.IPayloadContext;

/** Authoritative per-owner summary of all Pigmee workstations for the overview GUI. */
public record PigmeeOverviewPacket(
        List<Entry> entries,
        int maxOwned,
        int activeOwned,
        boolean remoteViewEnabled,
        boolean holdingRemote,
        UUID heldBoundActor,
        boolean openScreen,
        Component notice) implements CustomPacketPayload {
    public static final int CONTROL_NONE = 0;
    public static final int CONTROL_MANUAL = 1;
    public static final int CONTROL_AI = 2;

    public static final Type<PigmeeOverviewPacket> TYPE =
            new Type<>(ResourceLocation.parse("pigmeecraft:pigmee_overview"));

    public record Entry(
            UUID actorId,
            int variant,
            String state,
            String name,
            String dimension,
            int x,
            int y,
            int z,
            float health,
            float maxHealth,
            int controlMode,
            boolean recoverable,
            String detail) {}

    public static final StreamCodec<RegistryFriendlyByteBuf, PigmeeOverviewPacket> STREAM_CODEC =
            StreamCodec.ofMember(PigmeeOverviewPacket::write, PigmeeOverviewPacket::read);

    private void write(RegistryFriendlyByteBuf buf) {
        int count = Math.min(entries.size(), 256);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Entry e = entries.get(i);
            buf.writeUUID(e.actorId);
            buf.writeVarInt(e.variant);
            buf.writeUtf(e.state, 24);
            buf.writeUtf(e.name, 64);
            buf.writeUtf(e.dimension, 128);
            buf.writeInt(e.x);
            buf.writeInt(e.y);
            buf.writeInt(e.z);
            buf.writeFloat(e.health);
            buf.writeFloat(e.maxHealth);
            buf.writeVarInt(e.controlMode);
            buf.writeBoolean(e.recoverable);
            buf.writeUtf(e.detail, 128);
        }
        buf.writeVarInt(maxOwned);
        buf.writeVarInt(activeOwned);
        buf.writeBoolean(remoteViewEnabled);
        buf.writeBoolean(holdingRemote);
        buf.writeBoolean(heldBoundActor != null);
        if (heldBoundActor != null) buf.writeUUID(heldBoundActor);
        buf.writeBoolean(openScreen);
        ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buf, notice == null ? Component.empty() : notice);
    }

    private static PigmeeOverviewPacket read(RegistryFriendlyByteBuf buf) {
        int count = Math.min(buf.readVarInt(), 256);
        List<Entry> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(new Entry(
                    buf.readUUID(),
                    buf.readVarInt(),
                    buf.readUtf(24),
                    buf.readUtf(64),
                    buf.readUtf(128),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readFloat(),
                    buf.readFloat(),
                    buf.readVarInt(),
                    buf.readBoolean(),
                    buf.readUtf(128)));
        }
        int maxOwned = buf.readVarInt();
        int activeOwned = buf.readVarInt();
        boolean remoteView = buf.readBoolean();
        boolean holdingRemote = buf.readBoolean();
        UUID bound = buf.readBoolean() ? buf.readUUID() : null;
        boolean openScreen = buf.readBoolean();
        Component notice = ComponentSerialization.TRUSTED_STREAM_CODEC.decode(buf);
        return new PigmeeOverviewPacket(list, maxOwned, activeOwned, remoteView, holdingRemote, bound, openScreen, notice);
    }

    @Override
    public Type<PigmeeOverviewPacket> type() {
        return TYPE;
    }

    public static void handle(PigmeeOverviewPacket packet, IPayloadContext context) {
        context.enqueueWork(() -> com.moakiee.pigmeecraft.client.workstation.PigmeeOverviewScreen.receive(packet));
    }
}
