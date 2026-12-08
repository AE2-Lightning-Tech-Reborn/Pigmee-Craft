package com.moakiee.pigmeecraft.client.workstation;

import com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeMenuStatePacket;
import com.moakiee.pigmeecraft.workstation.PigmeeSnapshotAssembly;
import com.moakiee.pigmeecraft.workstation.PigmeeSnapshotPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Applies a complete snapshot on the client thread and clears incomplete transfers on exit. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeSnapshotReceiver {
    private static final PigmeeSnapshotAssembly[] pending = {new PigmeeSnapshotAssembly(), new PigmeeSnapshotAssembly()};
    private static final int[] deadlines = new int[2];
    private static Object connection, level;
    private static int ticks;
    public static void receive(PigmeeSnapshotPacket part) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.getConnection() == null) { clear(); return; }
        if (connection != mc.getConnection() || level != mc.level) clear();
        connection = mc.getConnection(); level = mc.level;
        if (part.index() == 0) deadlines[part.kind()] = ticks + 200;
        byte[] complete = pending[part.kind()].accept(part); if (complete == null) return;
        var buffer = new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.wrappedBuffer(complete), mc.level.registryAccess());
        try {
            if (part.kind() == PigmeeSnapshotPacket.STATE) {
                var packet = PigmeeControlStatePacket.STREAM_CODEC.decode(buffer);
                if (buffer.isReadable()) throw new io.netty.handler.codec.DecoderException("Trailing Pigmee state bytes");
                PigmeeControlScreen.receive(packet);
            } else {
                var packet = PigmeeMenuStatePacket.STREAM_CODEC.decode(buffer);
                if (buffer.isReadable()) throw new io.netty.handler.codec.DecoderException("Trailing Pigmee menu bytes");
                PigmeeControlScreen.receiveMenu(packet);
            }
        } finally { buffer.release(); }
    }
    public static void clear(int kind) { pending[kind].clear(); deadlines[kind] = 0; }
    public static void clear() { clear(0); clear(1); connection = level = null; }
    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) { clear(); }
    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        ticks++; var mc = Minecraft.getInstance();
        if (connection != mc.getConnection() || level != mc.level) { clear(); return; }
        for (int kind = 0; kind < 2; kind++) if (deadlines[kind] != 0 && ticks > deadlines[kind]) clear(kind);
    }
}
