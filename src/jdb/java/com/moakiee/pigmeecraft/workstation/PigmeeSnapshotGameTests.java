package com.moakiee.pigmeecraft.workstation;

import java.util.Arrays;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_snapshots")
@PrefixGameTestTemplate(false)
public final class PigmeeSnapshotGameTests {
    @GameTest(template = "empty")
    public static void exactPartsAndFinalPartialPartRoundTrip(GameTestHelper h) {
        for (int size : new int[]{1, PigmeeSnapshotPacket.PART_BYTES, PigmeeSnapshotPacket.PART_BYTES + 1, 11 * PigmeeSnapshotPacket.PART_BYTES + 19}) {
            byte[] value = new byte[size]; new java.util.Random(size).nextBytes(value);
            var assembly = new PigmeeSnapshotAssembly(); var id = UUID.randomUUID(); byte[] complete = null;
            for (int offset = 0, index = 0; offset < size; offset += PigmeeSnapshotPacket.PART_BYTES, index++) {
                var part = new PigmeeSnapshotPacket(id, PigmeeSnapshotPacket.STATE, index, size, Arrays.copyOfRange(value, offset, Math.min(size, offset + PigmeeSnapshotPacket.PART_BYTES)));
                var buffer = buffer(h);
                try { PigmeeSnapshotPacket.STREAM_CODEC.encode(buffer, part); complete = assembly.accept(PigmeeSnapshotPacket.STREAM_CODEC.decode(buffer)); h.assertTrue(!buffer.isReadable(), "part codec consumes every byte"); }
                finally { buffer.release(); }
                if (offset + PigmeeSnapshotPacket.PART_BYTES < size) h.assertTrue(complete == null, "incomplete transfer is never applied");
            }
            h.assertTrue(Arrays.equals(value, complete) && assembly.retainedBytes() == 0, "full byte-exact transfer and immediate buffer release");
        }
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void crossedMissingAndRepeatedPartsClearIncompleteState(GameTestHelper h) {
        int partSize = PigmeeSnapshotPacket.PART_BYTES, length = 3 * partSize; var id = UUID.randomUUID();
        for (int fault = 0; fault < 5; fault++) {
            var assembly = new PigmeeSnapshotAssembly(); assembly.accept(new PigmeeSnapshotPacket(id, 0, 0, length, new byte[partSize]));
            var invalid = switch (fault) {
                case 0 -> new PigmeeSnapshotPacket(UUID.randomUUID(), 0, 1, length, new byte[partSize]);
                case 1 -> new PigmeeSnapshotPacket(id, 1, 1, length, new byte[partSize]);
                case 2 -> new PigmeeSnapshotPacket(id, 0, 2, length, new byte[partSize]);
                case 3 -> new PigmeeSnapshotPacket(id, 0, 1, length + 1, new byte[partSize]);
                default -> new PigmeeSnapshotPacket(id, 0, 1, length, new byte[partSize]);
            };
            h.assertTrue(assembly.accept(invalid) == null, "fault produces no complete snapshot");
            if (fault == 4) assembly.accept(invalid);
            h.assertTrue(assembly.retainedBytes() == 0, "missing, crossed and duplicate continuation bytes discarded");
            h.assertTrue(Arrays.equals(assembly.accept(new PigmeeSnapshotPacket(UUID.randomUUID(), 1, 0, 1, new byte[]{7})), new byte[]{7}), "fresh transfer succeeds after invalid continuation");
        }
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void invalidHeadersFailBeforeReadingOrReservingPayload(GameTestHelper h) {
        for (int[] header : new int[][]{{2, 0, 1}, {0, -1, 1}, {0, 1, 1}, {0, 0, 0}, {0, 0, -1}, {0, 0, PigmeeSnapshotPacket.MAX_BYTES + 1}}) {
            var buffer = buffer(h);
            try {
                buffer.writeUUID(UUID.randomUUID()); buffer.writeByte(header[0]); buffer.writeVarInt(header[1]); buffer.writeVarInt(header[2]);
                boolean rejected = false; try { PigmeeSnapshotPacket.STREAM_CODEC.decode(buffer); } catch (io.netty.handler.codec.DecoderException expected) { rejected = true; }
                h.assertTrue(rejected && !buffer.isReadable(), "invalid header rejected before absent data length");
            } finally { buffer.release(); }
        }
        var assembly = new PigmeeSnapshotAssembly();
        assembly.accept(new PigmeeSnapshotPacket(UUID.randomUUID(), 0, 0, PigmeeSnapshotPacket.MAX_BYTES, new byte[PigmeeSnapshotPacket.PART_BYTES]));
        h.assertTrue(assembly.retainedBytes() == PigmeeSnapshotPacket.PART_BYTES, "maximum declared size retains only received part");
        assembly.clear(); h.assertTrue(assembly.retainedBytes() == 0, "exit/expiry clears pending data"); h.succeed();
    }
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void fullInventoryAndMaximumNativeMenuPreserveAllNbt(GameTestHelper h) {
        var inventory = java.util.stream.IntStream.range(0, 41).mapToObj(PigmeeLargeSnapshotTests::stack).toList();
        var state = new PigmeeControlStatePacket(UUID.randomUUID(), UUID.randomUUID(), true, true, 20, 20, 0, 0, false, 0, inventory, new PigmeeRenderState(16, .05F, .1F, 5, 0, 0, 0, 0, 0, 0), "ready");
        var buffer = buffer(h);
        try {
            PigmeeControlStatePacket.STREAM_CODEC.encode(buffer, state); h.assertTrue(buffer.readableBytes() > 2 * 1024 * 1024, "inventory exceeds actual TCP frame limit");
            var copy = PigmeeControlStatePacket.STREAM_CODEC.decode(buffer);
            for (int slot = 0; slot < 41; slot++) PigmeeLargeSnapshotTests.verify(copy.inventory().get(slot), slot);
            buffer.clear();
            var slots = java.util.stream.IntStream.range(0, PigmeeMenuStatePacket.MAX_SLOTS).mapToObj(slot -> new PigmeeMenuStatePacket.SlotView(PigmeeLargeSnapshotTests.stack(slot), -1)).toList();
            var menu = new PigmeeMenuStatePacket(state.token(), UUID.randomUUID(), true, 1, -1, 0, net.minecraft.network.chat.Component.literal("Large native menu"), slots, PigmeeLargeSnapshotTests.stack(128));
            PigmeeMenuStatePacket.STREAM_CODEC.encode(buffer, menu); h.assertTrue(buffer.readableBytes() > 8 * 1024 * 1024, "maximum menu exceeds native uncompressed packet limit");
            var menuCopy = PigmeeMenuStatePacket.STREAM_CODEC.decode(buffer);
            for (int slot = 0; slot < 128; slot++) PigmeeLargeSnapshotTests.verify(menuCopy.slots().get(slot).stack(), slot);
            PigmeeLargeSnapshotTests.verify(menuCopy.carried(), 128); h.assertTrue(!buffer.isReadable(), "complete menu and cursor consume every byte");
        } finally { buffer.release(); }
        h.succeed();
    }
    private static RegistryFriendlyByteBuf buffer(GameTestHelper h) { return new RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), h.getLevel().registryAccess()); }
    @GameTest(template = "empty")
    public static void metadataOnlyStateRetainsInventoryAndRejectsIncompleteOpening(GameTestHelper h) {
        var stacks = java.util.stream.IntStream.range(0, 41).mapToObj(PigmeeLargeSnapshotTests::stack).toList();
        var resources = new PigmeeRenderState(6, .07F, .115F, 3.75F, 1.5F, 8, 100, .4F, Integer.MIN_VALUE, 3);
        var update = new PigmeeControlStatePacket(UUID.randomUUID(), UUID.randomUUID(), true, false, 17, 12, 45, -20, true, 8, java.util.List.of(), resources, "ready");
        var buffer = buffer(h);
        try {
            PigmeeControlStatePacket.STREAM_CODEC.encode(buffer, update); h.assertTrue(buffer.readableBytes() < 256, "resource-only state has no inventory bytes");
            var decoded = PigmeeControlStatePacket.STREAM_CODEC.decode(buffer);
            h.assertTrue(decoded.equals(update) && !buffer.isReadable(), "all metadata preserved without an inventory payload");
            var combined = decoded.withInventory(stacks);
            h.assertTrue(combined.render().equals(resources) && combined.selected() == 8 && combined.inventory().size() == 41, "merge keeps new resources and complete previous inventory");
            for (int slot = 0; slot < 41; slot++) PigmeeLargeSnapshotTests.verify(combined.inventory().get(slot), slot);
        } finally { buffer.release(); }
        boolean rejected = false;
        try { new PigmeeControlStatePacket(update.actor(), update.token(), true, true, 20, 20, 0, 0, false, 0, java.util.List.of(), resources, "ready"); }
        catch (IllegalArgumentException expected) { rejected = true; }
        h.assertTrue(rejected, "opening requires a complete 41-slot inventory"); h.succeed();
    }
}
