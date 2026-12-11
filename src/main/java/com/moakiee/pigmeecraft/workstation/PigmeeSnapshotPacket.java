package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.network.PigmeeNetwork;
import io.netty.buffer.Unpooled;
import java.util.UUID;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkEvent;

/** Large server snapshots use small frames even when NBT cannot be compressed. */
public record PigmeeSnapshotPacket(UUID transfer, int kind, int index, int length, byte[] data) {
    public static final int STATE = 0, MENU = 1, PART_BYTES = 256 * 1024;
    // The largest menu has 128 slots and a cursor; each native NBT component has a 2 MiB read budget.
    public static final int MAX_BYTES = (PigmeeMenuStatePacket.MAX_SLOTS + 1) * 2 * 1024 * 1024 + 1024 * 1024;

    public PigmeeSnapshotPacket {
        validate(kind, index, length);
        int expected = Math.min(PART_BYTES, length - index * PART_BYTES);
        if (data.length != expected) throw new IllegalArgumentException("Invalid snapshot part length");
    }

    private static void validate(int kind, int index, int length) {
        if (kind < STATE || kind > MENU || length <= 0 || length > MAX_BYTES || index < 0 || index >= (length + PART_BYTES - 1) / PART_BYTES)
            throw new IllegalArgumentException("Invalid snapshot header");
    }

    public static void encode(PigmeeSnapshotPacket v, FriendlyByteBuf b) {
        b.writeUUID(v.transfer);
        b.writeByte(v.kind);
        b.writeVarInt(v.index);
        b.writeVarInt(v.length);
        b.writeByteArray(v.data);
    }

    public static PigmeeSnapshotPacket decode(FriendlyByteBuf b) {
        var transfer = b.readUUID(); int kind = b.readUnsignedByte(), index = b.readVarInt(), length = b.readVarInt();
        try { validate(kind, index, length); return new PigmeeSnapshotPacket(transfer, kind, index, length, b.readByteArray(PART_BYTES)); }
        catch (IllegalArgumentException failure) { throw new io.netty.handler.codec.DecoderException("Invalid Pigmee snapshot part", failure); }
    }

    public static void handle(PigmeeSnapshotPacket packet, Supplier<NetworkEvent.Context> supplier) {
        NetworkEvent.Context context = supplier.get();
        context.enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT,
                () -> () -> com.moakiee.pigmeecraft.client.workstation.PigmeeSnapshotReceiver.receive(packet)));
        context.setPacketHandled(true);
    }

    static void send(ServerPlayer player, PigmeeControlStatePacket packet) { send(player, STATE, packet, PigmeeControlStatePacket::encode); }
    static void send(ServerPlayer player, PigmeeMenuStatePacket packet) { send(player, MENU, packet, PigmeeMenuStatePacket::encode); }

    private static <T> void send(ServerPlayer player, int kind, T packet, BiConsumer<T, FriendlyByteBuf> encoder) {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            encoder.accept(packet, buffer); int length = buffer.readableBytes();
            var manager = PigmeeWorkstationRuntime.existingManager(player.server);
            if (manager != null) { var actor = packet instanceof PigmeeControlStatePacket state ? manager.active(state.actor()) : packet instanceof PigmeeMenuStatePacket menu ? manager.controls().actorForToken(player, menu.token()) : null; if (actor != null) actor.performance.sync(length); }
            if (length <= PART_BYTES) { PigmeeNetwork.sendToPlayer(player, packet); return; }
            if (length > MAX_BYTES) throw new IllegalStateException("Pigmee snapshot exceeds native menu budget");
            var transfer = UUID.randomUUID();
            for (int index = 0; buffer.isReadable(); index++) {
                byte[] part = new byte[Math.min(PART_BYTES, buffer.readableBytes())]; buffer.readBytes(part);
                PigmeeNetwork.sendToPlayer(player, new PigmeeSnapshotPacket(transfer, kind, index, length, part));
            }
        } finally { buffer.release(); }
    }
}
