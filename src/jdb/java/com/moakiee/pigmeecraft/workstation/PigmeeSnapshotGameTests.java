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
    @GameTest(template = "empty", timeoutTicks = 200)
    public static void idleLargeMenuAvoidsCopiesAndDetectsComponentOnlyChanges(GameTestHelper h) {
        var level = h.getLevel(); var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var owner = new net.minecraft.server.level.ServerPlayer(level.getServer(), level,
                new com.mojang.authlib.GameProfile(UUID.randomUUID(), "SnapshotAllocationQA"), net.minecraft.server.level.ClientInformation.createDefault()) {
            @Override public net.minecraft.core.BlockPos adjustSpawnLocation(net.minecraft.server.level.ServerLevel world, net.minecraft.core.BlockPos pos) { return pos; }
        };
        owner.moveTo(82008.5, 100, 82008.5, 0, 0);
        var actor = manager.create(owner.getUUID(), level, owner.position().add(0, 0, 1), 0);
        owner.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                com.moakiee.pigmeecraft.registry.PigmeeItems.PIGMEE_REMOTE_CONTROL.get().getDefaultInstance());
        PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
        var lease = manager.controls().acquire(owner, actor.getUUID());
        var storage = new net.minecraft.world.SimpleContainer(128);
        for (int slot = 0; slot < 128; slot++) storage.setItem(slot, PigmeeLargeSnapshotTests.stack(slot));
        var nativeMenu = new net.minecraft.world.inventory.AbstractContainerMenu(null, 1) {
            { for (int i = 0; i < 128; i++) addSlot(new net.minecraft.world.inventory.Slot(storage, i, 0, 0)); }
            @Override public net.minecraft.world.item.ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int slot) { return net.minecraft.world.item.ItemStack.EMPTY; }
            @Override public boolean stillValid(net.minecraft.world.entity.player.Player player) { return true; }
        };
        nativeMenu.setCarried(PigmeeLargeSnapshotTests.stack(128)); actor.containerMenu = nativeMenu;
        actor.beginAction(() -> true);
        try {
            h.assertTrue(lease.menus.adopt(), "large native menu adopted");
            var before = lease.menus.snapshot();
            for (int i = 0; i < 4; i++) lease.menus.refresh();
            var bean = (com.sun.management.ThreadMXBean) java.lang.management.ManagementFactory.getThreadMXBean();
            h.assertTrue(bean.isThreadAllocatedMemorySupported(), "verification JVM exposes allocation counters");
            bean.setThreadAllocatedMemoryEnabled(true); long thread = Thread.currentThread().threadId();
            long start = bean.getThreadAllocatedBytes(thread);
            for (int i = 0; i < 100; i++) h.assertTrue(!lease.menus.refresh(), "unchanged menu retains revision");
            long allocated = bean.getThreadAllocatedBytes(thread) - start;
            System.out.println("PIGMEE_IDLE_MENU_ALLOCATED_BYTES=" + allocated);
            h.assertTrue(allocated < 512 * 1024, "100 unchanged 128-slot refreshes allocate less than 512 KiB: " + allocated);
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    storage.getItem(64), tag -> tag.putInt("RemoteRevision", 1));
            h.assertTrue(lease.menus.refresh(), "same item/count with changed component advances revision");
            var after = lease.menus.snapshot();
            h.assertTrue(after.revision() == before.revision() + 1 && after.slots().get(64).stack().get(
                    net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getInt("RemoteRevision") == 1,
                    "new snapshot captures component-only mutation");
            h.assertTrue(!before.slots().get(64).stack().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().contains("RemoteRevision"),
                    "previous capture remains independent");
            net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                    nativeMenu.getCarried(), tag -> tag.putInt("CursorRevision", 1));
            h.assertTrue(lease.menus.refresh(), "cursor component-only change advances revision");
            h.assertTrue(lease.menus.snapshot().carried().get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getInt("CursorRevision") == 1,
                    "new cursor component captured");
        } finally { actor.endAction(); manager.controls().release(owner, lease.token); manager.deactivate(actor.getUUID()); }
        h.succeed();
    }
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
    public static void compactRepliesPreserveLargeMenusAndConfirmQueuedClicks(GameTestHelper h) {
        var slots = java.util.stream.IntStream.range(0, 128).mapToObj(slot -> new PigmeeMenuStatePacket.SlotView(PigmeeLargeSnapshotTests.stack(slot), -1)).toList();
        var menu = new PigmeeMenuStatePacket(UUID.randomUUID(), UUID.randomUUID(), true, 1, -1, 0,
                net.minecraft.network.chat.Component.literal("Reply QA"), slots, PigmeeLargeSnapshotTests.stack(128));
        for (int status = PigmeeMenuStatePacket.ACCEPTED; status <= PigmeeMenuStatePacket.REJECTED; status++) {
            var queue = new PigmeeMenuQueue(); queue.update(menu);
            queue.offer(0, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE);
            queue.offer(1, 0, net.minecraft.world.inventory.ClickType.QUICK_MOVE);
            h.assertTrue(queue.tick(7) != null, "first queued request dispatched");
            var reply = new PigmeeMenuReplyPacket(menu.token(), menu.menuToken(), menu.revision(), 7, status);
            var buffer = buffer(h);
            try {
                PigmeeMenuReplyPacket.STREAM_CODEC.encode(buffer, reply);
                h.assertTrue(buffer.readableBytes() < 48, "reply size is independent of 9 MB menu");
                var decoded = PigmeeMenuReplyPacket.STREAM_CODEC.decode(buffer);
                h.assertTrue(reply.equals(decoded) && !buffer.isReadable(), "reply fields round trip exactly");
                var applied = decoded.apply(menu);
                h.assertTrue(applied != null && applied.carried() == menu.carried() && applied.title() == menu.title(), "reply retains authoritative cursor and title");
                for (int slot = 0; slot < 128; slot++) {
                    h.assertTrue(applied.slots().get(slot).stack() == menu.slots().get(slot).stack(), "reply reuses complete slot state");
                    PigmeeLargeSnapshotTests.verify(applied.slots().get(slot).stack(), slot);
                }
                PigmeeLargeSnapshotTests.verify(applied.carried(), 128); queue.update(applied);
                if (status == PigmeeMenuStatePacket.ACCEPTED) h.assertTrue(queue.tick(8).slot() == 1, "accepted no-op permits next queued click");
                else if (status == PigmeeMenuStatePacket.REJECTED) h.assertTrue(queue.tick(8) == null && "rejected".equals(queue.notice()), "permanent rejection ends chain");
                else {
                    h.assertTrue(queue.tick(8) == null && queue.tick(8) == null, "explicit retryable denial waits two ticks");
                    h.assertTrue(queue.tick(8).slot() == 0, "unchanged intent retries with a new sequence");
                }
            } finally { buffer.release(); }
        }
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void unrelatedAndLateRepliesCannotReplaceOrAcknowledgeMenus(GameTestHelper h) {
        var menu = new PigmeeMenuStatePacket(UUID.randomUUID(), UUID.randomUUID(), true, 3, 5, PigmeeMenuStatePacket.ACCEPTED,
                net.minecraft.network.chat.Component.literal("Current menu"), java.util.List.of(new PigmeeMenuStatePacket.SlotView(net.minecraft.world.item.ItemStack.EMPTY, 0)), net.minecraft.world.item.ItemStack.EMPTY);
        for (int fault = 0; fault < 5; fault++) {
            var reply = new PigmeeMenuReplyPacket(fault == 0 ? UUID.randomUUID() : menu.token(), fault == 1 ? UUID.randomUUID() : menu.menuToken(),
                    fault == 2 ? 2 : fault == 3 ? 4 : 3, 7, PigmeeMenuStatePacket.ACCEPTED);
            var current = fault == 4 ? new PigmeeMenuStatePacket(menu.token(), menu.menuToken(), false, 3, 5, 1, menu.title(), java.util.List.of(), menu.carried()) : menu;
            var queue = new PigmeeMenuQueue(); queue.update(current); queue.offer(0, 0, net.minecraft.world.inventory.ClickType.PICKUP);
            var request = queue.tick(7);
            h.assertTrue(reply.apply(current) == null, "wrong lease, generation, revision or closed menu ignored");
            if (request != null) h.assertTrue(queue.tick(8) == null, "unrelated reply cannot release pending click");
        }
        var queue = new PigmeeMenuQueue(); queue.update(menu);
        queue.offer(0, 0, net.minecraft.world.inventory.ClickType.PICKUP); queue.offer(0, 0, net.minecraft.world.inventory.ClickType.PICKUP); queue.tick(7);
        for (int sequence : new int[]{4, 2000}) {
            menu = new PigmeeMenuReplyPacket(menu.token(), menu.menuToken(), menu.revision(), sequence, PigmeeMenuStatePacket.REJECTED).apply(menu);
            queue.update(menu); h.assertTrue(queue.tick(8) == null, "unrelated sequence cannot acknowledge pending click");
        }
        queue.update(new PigmeeMenuReplyPacket(menu.token(), menu.menuToken(), menu.revision(), 7, PigmeeMenuStatePacket.ACCEPTED).apply(menu));
        h.assertTrue(queue.tick(8) != null, "a high rejected sequence cannot suppress the matching legitimate confirmation");
        h.assertTrue(new PigmeeMenuReplyPacket(menu.token(), menu.menuToken(), 3, 7, 1).apply(null) == null, "reply cannot open a menu");
        h.succeed();
    }
    @GameTest(template = "empty")
    public static void invalidAndTruncatedReplyHeadersAreRejected(GameTestHelper h) {
        for (int[] header : new int[][]{{-1, 0, 1}, {0, -1, 1}, {0, 0, 0}, {0, 0, 5}}) {
            var buffer = buffer(h);
            try {
                buffer.writeUUID(UUID.randomUUID()); buffer.writeUUID(UUID.randomUUID()); buffer.writeVarInt(header[0]); buffer.writeVarInt(header[1]); buffer.writeByte(header[2]);
                boolean rejected = false;
                try { PigmeeMenuReplyPacket.STREAM_CODEC.decode(buffer); } catch (io.netty.handler.codec.DecoderException expected) { rejected = true; }
                h.assertTrue(rejected, "invalid reply header rejected");
            } finally { buffer.release(); }
        }
        var buffer = buffer(h);
        try {
            var reply = new PigmeeMenuReplyPacket(UUID.randomUUID(), UUID.randomUUID(), Integer.MAX_VALUE, Integer.MAX_VALUE, PigmeeMenuStatePacket.REJECTED);
            PigmeeMenuReplyPacket.STREAM_CODEC.encode(buffer, reply);
            byte[] bytes = new byte[buffer.readableBytes()]; buffer.readBytes(bytes);
            for (int length = 0; length < bytes.length; length++) {
                buffer.clear(); buffer.writeBytes(bytes, 0, length); boolean rejected = false;
                try { PigmeeMenuReplyPacket.STREAM_CODEC.decode(buffer); } catch (IndexOutOfBoundsException | io.netty.handler.codec.DecoderException expected) { rejected = true; }
                h.assertTrue(rejected, "every reply truncation rejected");
            }
            buffer.clear(); buffer.writeBytes(bytes);
            h.assertTrue(PigmeeMenuReplyPacket.STREAM_CODEC.decode(buffer).equals(reply), "largest sequence and revision are accepted");
        } finally { buffer.release(); }
        h.succeed();
    }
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
