package com.moakiee.pigmeecraft.workstation;

import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import io.netty.util.AttributeKey;
import java.util.concurrent.atomic.AtomicReference;

/** Counts the current viewer connection, including native remote chunks and owner background traffic. */
final class PigmeeWireMetrics extends ChannelDuplexHandler {
    private static final AttributeKey<PigmeeWireMetrics> KEY = AttributeKey.valueOf("pigmeecraft:workstation_wire_metrics");
    private final AtomicReference<PigmeeControlLeases.Lease> current = new AtomicReference<>();
    static void bind(PigmeeControlLeases.Lease lease) {
        if (lease.controller.connection == null) return;
        var connection = lease.controller.connection.getConnection();
        if (connection == null || connection.isMemoryConnection()) return;
        var channel = connection.channel();
        if (channel == null) return;
        lease.wireMetricsActive = true;
        channel.eventLoop().execute(() -> {
            if (!lease.wireMetricsActive || !channel.isActive()) return;
            var counter = channel.attr(KEY).get();
            if (counter == null) { counter = new PigmeeWireMetrics(); channel.attr(KEY).set(counter); channel.pipeline().addFirst("pigmee-workstation-wire", counter); }
            counter.current.set(lease); lease.actor.performance.viewerWireAvailable = true;
        });
    }
    static void unbind(PigmeeControlLeases.Lease lease) {
        lease.wireMetricsActive = false;
        if (lease.controller.connection == null) return;
        var connection = lease.controller.connection.getConnection();
        var channel = connection == null ? null : connection.channel();
        if (channel == null) return;
        var counter = channel.attr(KEY).get();
        if (counter != null) counter.current.compareAndSet(lease, null);
    }
    @Override public void write(ChannelHandlerContext ctx, Object message, ChannelPromise promise) throws Exception {
        var lease = current.get(); if (lease != null && lease.wireMetricsActive && message instanceof ByteBuf bytes) lease.actor.performance.viewerWireSent.addAndGet(bytes.readableBytes()); super.write(ctx, message, promise);
    }
    @Override public void channelRead(ChannelHandlerContext ctx, Object message) throws Exception {
        var lease = current.get(); if (lease != null && lease.wireMetricsActive && message instanceof ByteBuf bytes) lease.actor.performance.viewerWireReceived.addAndGet(bytes.readableBytes()); super.channelRead(ctx, message);
    }
}
