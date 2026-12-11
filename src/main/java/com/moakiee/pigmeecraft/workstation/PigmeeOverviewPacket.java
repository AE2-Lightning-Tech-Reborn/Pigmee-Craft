package com.moakiee.pigmeecraft.workstation;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Authoritative per-owner summary of all Pigmee workstations for the overview GUI. */
public record PigmeeOverviewPacket(
        List<Entry> entries,
        int maxOwned,
        int activeOwned,
        boolean remoteViewEnabled,
        boolean holdingRemote,
        UUID heldBoundActor,
        boolean openScreen,
        Component notice) {
    public static final int CONTROL_NONE = 0;
    public static final int CONTROL_MANUAL = 1;
    public static final int CONTROL_AI = 2;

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

    public static void encode(PigmeeOverviewPacket v, FriendlyByteBuf buf) {
        int count = Math.min(v.entries.size(), 256);
        buf.writeVarInt(count);
        for (int i = 0; i < count; i++) {
            Entry e = v.entries.get(i);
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
        buf.writeVarInt(v.maxOwned);
        buf.writeVarInt(v.activeOwned);
        buf.writeBoolean(v.remoteViewEnabled);
        buf.writeBoolean(v.holdingRemote);
        buf.writeBoolean(v.heldBoundActor != null);
        if (v.heldBoundActor != null) buf.writeUUID(v.heldBoundActor);
        buf.writeBoolean(v.openScreen);
        buf.writeComponent(v.notice == null ? Component.empty() : v.notice);
    }

    public static PigmeeOverviewPacket decode(FriendlyByteBuf buf) {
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
        Component notice = buf.readComponent();
        return new PigmeeOverviewPacket(list, maxOwned, activeOwned, remoteView, holdingRemote, bound, openScreen, notice);
    }

    public static void handle(PigmeeOverviewPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeOverviewScreen.receive(packet)));
        context.setPacketHandled(true);
    }
}
