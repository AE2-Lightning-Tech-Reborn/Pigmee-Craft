package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.protocol.game.ClientboundMapItemDataPacket;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MapItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_maps")
@PrefixGameTestTemplate(false)
public final class PigmeeMapGameTests {
    private static int fixtures;

    @GameTest(template = "empty")
    public static void completeRenderInventoryAndCollisionStateRoundTrip(GameTestHelper h) {
        var f = new Fixture(h); f.actor.getInventory().selected = 8; f.actor.noPhysics = true;
        f.actor.getInventory().setItem(8, new ItemStack(net.minecraft.world.item.Items.BOW));
        f.actor.getInventory().setItem(9, new ItemStack(net.minecraft.world.item.Items.ARROW, 64));
        f.actor.getInventory().setItem(38, new ItemStack(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE));
        f.actor.getInventory().setItem(40, new ItemStack(net.minecraft.world.item.Items.SHIELD));
        var state = PigmeeControlStatePacket.of(f.lease, true);
        f.actor.getInventory().getItem(9).shrink(1);
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), f.level.registryAccess());
        try {
            PigmeeControlStatePacket.STREAM_CODEC.encode(buffer, state); var received = PigmeeControlStatePacket.STREAM_CODEC.decode(buffer);
            h.assertTrue(received.noPhysics() && received.selected() == 8 && received.inventory().size() == 41 && received.hotbar().size() == 9
                    && received.inventory().get(9).getCount() == 64 && received.inventory().get(38).is(net.minecraft.world.item.Items.DIAMOND_CHESTPLATE)
                    && received.inventory().get(40).is(net.minecraft.world.item.Items.SHIELD) && !buffer.isReadable(), "render state preserves all slots, collision flag and selection with independent item copies");
        } finally { buffer.release(); }
        f.finish();
    }

    @GameTest(template = "empty")
    public static void initialSnapshotIncrementalAndReequip(GameTestHelper h) {
        var f = new Fixture(h); var map = f.map((byte) 46); f.actor.getInventory().setItem(0, map);
        var update = f.patch(map, (byte) 47); f.actor.connection.send(update);
        var full = f.owner.maps.getFirst();
        h.assertTrue(full.colorPatch().orElseThrow().width() == 128 && full.colorPatch().orElseThrow().height() == 128
                && full.colorPatch().orElseThrow().mapColors()[0] == 46 && full.decorations().isPresent(), "first native update replaces consumed dirty patch with full colors and decorations");
        MapItem.getSavedData(map, f.level).colors[0] = 48;
        h.assertTrue(full.colorPatch().orElseThrow().mapColors()[0] == 46, "initial map snapshot owns its color array");
        f.actor.connection.send(update);
        h.assertTrue(f.owner.maps.size() == 2 && f.owner.maps.getLast() == update, "later native incremental packets forwarded intact");
        f.actor.getInventory().setItem(0, ItemStack.EMPTY); f.actor.connection.send(update);
        h.assertTrue(f.owner.maps.size() == 2 && sentMaps(f.lease) == 0, "unequipped maps stop forwarding and release cache");
        f.actor.getInventory().setItem(0, map); f.actor.connection.send(update);
        h.assertTrue(f.owner.maps.size() == 3 && f.owner.maps.getLast().colorPatch().orElseThrow().mapColors()[0] == 48, "reequipping sends fresh complete map");
        f.finish();
    }

    @GameTest(template = "empty")
    public static void twoHandCacheStaysBoundedAcrossMapRotation(GameTestHelper h) {
        var f = new Fixture(h);
        for (int i = 0; i < 12; i++) {
            var main = f.map((byte) i); var off = f.map((byte) (i + 12));
            f.actor.getInventory().setItem(0, main); f.actor.getInventory().setItem(40, off);
            f.actor.connection.send(f.patch(main, (byte) i));
            h.assertTrue(sentMaps(f.lease) == 2 && f.owner.maps.size() == (i + 1) * 2, "each hand sends one full snapshot and retired map IDs are removed");
        }
        var main = f.actor.getMainHandItem(); f.actor.getInventory().setItem(40, main.copy()); f.actor.connection.send(f.patch(main, (byte) 1));
        h.assertTrue(sentMaps(f.lease) == 1, "same map in both hands shares one cache entry");
        var hidden = f.map((byte) 64); f.actor.getInventory().setItem(9, hidden); int before = f.owner.maps.size(); f.actor.connection.send(f.patch(hidden, (byte) 65));
        h.assertTrue(f.owner.maps.size() == before, "maps outside both hands do not subscribe"); f.finish();
    }

    @GameTest(template = "empty")
    public static void invalidViewerAndStaleBodyCannotReceiveMaps(GameTestHelper h) {
        var f = new Fixture(h); var map = f.map((byte) 46); f.actor.getInventory().setItem(0, map); var packet = f.patch(map, (byte) 47);
        int deadline = deadline(f.lease); f.actor.connection.send(packet);
        h.assertTrue(deadline(f.lease) == deadline, "map forwarding never renews heartbeat lease");
        f.owner.maps.clear();
        f.owner.accepting = false; f.actor.connection.send(packet); f.owner.accepting = true;
        f.owner.getInventory().setItem(0, ItemStack.EMPTY); f.actor.connection.send(packet); f.owner.getInventory().setItem(0, f.remote.copy());
        f.owner.moveTo(f.actor.getX() + 40, 96, f.actor.getZ(), 0, 0); f.actor.connection.send(packet); f.owner.moveTo(f.actor.getX(), 96, f.actor.getZ() - 2, 0, 0);
        f.owner.setHealth(0); f.actor.connection.send(packet); f.owner.setHealth(20);
        var stale = new PigmeeServerPlayer(f.level, f.actor.getUUID(), f.owner.getUUID(), PigmeeVariant.NORMAL);
        f.manager.controls().forwardMap(stale, packet);
        h.assertTrue(f.owner.maps.isEmpty(), "disconnected, unbound, out of range, dead viewer and obsolete body are rejected");
        setDeadline(f.lease, f.level.getServer().getTickCount() - 1); f.actor.connection.send(packet);
        h.assertTrue(f.owner.maps.isEmpty(), "expired map lease is rejected before lease tick");
        f.manager.controls().releaseOwner(f.owner); f.owner.maps.clear(); f.actor.connection.send(packet);
        h.assertTrue(f.owner.maps.isEmpty(), "released lease does not deliver maps"); f.finish();
    }

    private static int sentMaps(PigmeeControlLeases.Lease lease) { return ((java.util.Set<?>) field(lease, "sentMaps")).size(); }
    private static int deadline(PigmeeControlLeases.Lease lease) { return (int) field(lease, "deadline"); }
    private static Object field(PigmeeControlLeases.Lease lease, String name) {
        try { var field = lease.getClass().getDeclaredField(name); field.setAccessible(true); return field.get(lease); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static void setDeadline(PigmeeControlLeases.Lease lease, int deadline) {
        try { var field = lease.getClass().getDeclaredField("deadline"); field.setAccessible(true); field.setInt(lease, deadline); }
        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
    }
    private static final class Fixture {
        final GameTestHelper h;
        final ServerLevel level;
        final PigmeeActorManager manager;
        final Principal owner;
        final PigmeeServerPlayer actor;
        final PigmeeControlLeases.Lease lease;
        final ItemStack remote;
        Fixture(GameTestHelper h) {
            this.h = h; level = h.getLevel(); manager = PigmeeWorkstationRuntime.manager(level.getServer()); owner = new Principal(level);
            int x = 32000 + ++fixtures * 64;
            for (int dx = -2; dx <= 2; dx++) for (int dz = -3; dz <= 2; dz++) level.setBlockAndUpdate(new BlockPos(x + dx, 95, 32000 + dz), Blocks.STONE.defaultBlockState());
            actor = manager.create(owner.getUUID(), level, new Vec3(x + .5, 96, 32000.5), 0); owner.moveTo(x + .5, 96, 31998.5, 0, 0);
            owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor); remote = owner.getMainHandItem().copy();
            lease = manager.controls().acquire(owner, actor.getUUID());
        }
        ItemStack map(byte color) {
            var stack = MapItem.create(level, 0, 0, (byte) 0, true, false); java.util.Arrays.fill(MapItem.getSavedData(stack, level).colors, color); return stack;
        }
        ClientboundMapItemDataPacket patch(ItemStack map, byte color) { return new ClientboundMapItemDataPacket(map.get(DataComponents.MAP_ID), (byte) 0, false, null, new MapItemSavedData.MapPatch(0, 0, 1, 1, new byte[]{color})); }
        void finish() { manager.deactivate(actor.getUUID()); h.succeed(); }
    }
    /** Captures server routing only; the hands probe checks actual client map application. */
    private static final class Principal extends ServerPlayer {
        final ArrayList<ClientboundMapItemDataPacket> maps = new ArrayList<>();
        boolean accepting = true;
        Principal(ServerLevel level) {
            super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "MapQA"), ClientInformation.createDefault());
            connection = new net.minecraft.server.network.ServerGamePacketListenerImpl(server, new net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND), this,
                    net.minecraft.server.network.CommonListenerCookie.createInitial(getGameProfile(), false)) {
                @Override public boolean isAcceptingMessages() { return accepting; }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet) { send(packet, null); }
                @Override public void send(net.minecraft.network.protocol.Packet<?> packet, net.minecraft.network.PacketSendListener listener) { if (packet instanceof ClientboundMapItemDataPacket map) maps.add(map); }
            };
        }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}
