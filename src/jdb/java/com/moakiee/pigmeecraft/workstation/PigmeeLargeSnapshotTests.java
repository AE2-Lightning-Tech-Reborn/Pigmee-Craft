package com.moakiee.pigmeecraft.workstation;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicLong;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/** Deterministic incompressible inventory and actual connection traffic counters. */
final class PigmeeLargeSnapshotTests {
    static final int BYTES_PER_SLOT = 70_000;
    static boolean enabled() { return Boolean.getBoolean("pigmeecraft.pigmeeLargeSnapshots"); }
    static byte[] bytes(int slot) {
        byte[] value = new byte[BYTES_PER_SLOT]; new java.util.Random(0x5049474d45454cL + slot).nextBytes(value); return value;
    }
    static ItemStack stack(int slot) {
        return stack(slot, 0);
    }
    static ItemStack stack(int slot, int revision) {
        var tag = new CompoundTag(); tag.putInt("slot", slot); tag.putInt("revision", revision); byte[] data = bytes(slot); data[0] ^= (byte) revision; tag.putByteArray("payload", data);
        var stack = new ItemStack(Items.STONE); stack.set(DataComponents.CUSTOM_DATA, CustomData.of(tag)); return stack;
    }
    static boolean large(ItemStack stack) { return stack.is(Items.STONE) && stack.has(DataComponents.CUSTOM_DATA); }
    static void verify(ItemStack stack, int slot) {
        verify(stack, slot, 0);
    }
    static boolean revision(ItemStack stack, int value) { return large(stack) && stack.get(DataComponents.CUSTOM_DATA).copyTag().getInt("revision") == value; }
    static void verify(ItemStack stack, int slot, int revision) {
        if (!large(stack) || stack.getCount() != 1) throw new AssertionError("large item identity/count slot=" + slot);
        var tag = stack.get(DataComponents.CUSTOM_DATA).copyTag();
        byte[] expected = bytes(slot); expected[0] ^= (byte) revision;
        if (tag.getInt("slot") != slot || tag.getInt("revision") != revision || !Arrays.equals(tag.getByteArray("payload"), expected)) throw new AssertionError("every NBT byte preserved slot=" + slot + " revision=" + revision);
    }
    static final class Traffic {
        final AtomicLong wire = new AtomicLong(), states = new AtomicLong(), menus = new AtomicLong(), nbt = new AtomicLong(), replies = new AtomicLong();
        Traffic(net.minecraft.network.Connection connection) {
            var pipeline = connection.channel().pipeline();
            pipeline.addFirst("pigmee-qa-wire", new io.netty.channel.ChannelOutboundHandlerAdapter() {
                @Override public void write(io.netty.channel.ChannelHandlerContext ctx, Object message, io.netty.channel.ChannelPromise promise) throws Exception {
                    if (message instanceof io.netty.buffer.ByteBuf buffer) wire.addAndGet(buffer.readableBytes());
                    super.write(ctx, message, promise);
                }
            });
            pipeline.addLast("pigmee-qa-snapshots", new io.netty.channel.ChannelOutboundHandlerAdapter() {
                @Override public void write(io.netty.channel.ChannelHandlerContext ctx, Object message, io.netty.channel.ChannelPromise promise) throws Exception {
                    if (message instanceof net.minecraft.network.protocol.common.ClientboundCustomPayloadPacket packet) {
                        if (packet.payload() instanceof PigmeeMenuReplyPacket) replies.incrementAndGet();
                        if (packet.payload() instanceof PigmeeControlStatePacket state) { states.incrementAndGet(); count(state.inventory()); }
                        if (packet.payload() instanceof PigmeeMenuStatePacket menu) { menus.incrementAndGet(); count(menu.slots().stream().map(PigmeeMenuStatePacket.SlotView::stack).toList()); }
                        if (packet.payload() instanceof PigmeeSnapshotPacket part && part.index() == 0) {
                            if (part.kind() == PigmeeSnapshotPacket.STATE) states.incrementAndGet(); else menus.incrementAndGet();
                            nbt.addAndGet(part.length());
                        }
                    }
                    super.write(ctx, message, promise);
                }
                private void count(java.util.List<ItemStack> stacks) {
                    for (var stack : stacks) if (large(stack)) nbt.addAndGet(BYTES_PER_SLOT);
                }
            });
        }
        String snapshot() { return "wireBytes=" + wire.get() + ", statePackets=" + states.get() + ", menuPackets=" + menus.get() + ", nbtBytes=" + nbt.get() + ", replies=" + replies.get(); }
    }
    static PigmeeControlLeases.Lease lease(PigmeeControlLeases controls, net.minecraft.server.level.ServerPlayer owner) throws ReflectiveOperationException {
        var field = PigmeeControlLeases.class.getDeclaredField("owners"); field.setAccessible(true);
        return (PigmeeControlLeases.Lease) ((java.util.Map<?, ?>) field.get(controls)).get(owner.getUUID());
    }
    static final class MaximumMenu extends net.minecraft.world.inventory.AbstractContainerMenu {
        MaximumMenu(int id) {
            super(net.minecraft.world.inventory.MenuType.GENERIC_9x6, id);
            var container = new net.minecraft.world.SimpleContainer(PigmeeMenuStatePacket.MAX_SLOTS);
            for (int slot = 0; slot < PigmeeMenuStatePacket.MAX_SLOTS; slot++) { container.setItem(slot, stack(slot)); addSlot(new net.minecraft.world.inventory.Slot(container, slot, slot % 9 * 18, slot / 9 * 18)); }
            setCarried(stack(PigmeeMenuStatePacket.MAX_SLOTS));
        }
        @Override public boolean stillValid(net.minecraft.world.entity.player.Player player) { return player.isAlive(); }
        @Override public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int index) { return ItemStack.EMPTY; }
    }
}
