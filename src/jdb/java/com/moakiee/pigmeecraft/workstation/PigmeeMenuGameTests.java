package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_menus")
@PrefixGameTestTemplate(false)
public final class PigmeeMenuGameTests {
    private static int nextFixture;

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void quickCraftUsesNativeDistributionAndRejectsForgedHeaders(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open();
        h.runAfterDelay(2, () -> {
            h.assertTrue(!f.click(1, -999, 3, ClickType.QUICK_CRAFT) && !f.click(1, 1, 0, ClickType.QUICK_CRAFT) && !f.click(1, -999, 8, ClickType.QUICK_CRAFT), "invalid header, slot and survival clone denied");
            h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "native pickup");
        });
        h.runAfterDelay(4, () -> h.assertTrue(f.click(2, -999, 0, ClickType.QUICK_CRAFT), "begin native drag"));
        h.runAfterDelay(6, () -> h.assertTrue(f.click(3, 1, 1, ClickType.QUICK_CRAFT), "first native destination"));
        h.runAfterDelay(8, () -> h.assertTrue(f.click(4, 2, 1, ClickType.QUICK_CRAFT), "second native destination"));
        h.runAfterDelay(10, () -> {
            h.assertTrue(f.click(5, -999, 2, ClickType.QUICK_CRAFT), "end native drag");
            h.assertTrue(f.chest.getItem(1).getCount() == 3 && f.chest.getItem(2).getCount() == 3 && f.actor.containerMenu.getCarried().getCount() == 1, "seven diamonds split three, three and cursor one");
            f.lease.menus.close(); h.assertTrue(f.actor.getInventory().countItem(Items.DIAMOND) == 1 && f.actor.containerMenu.getCarried().isEmpty(), "close returns native remainder"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeChestSplitTransferAndCursorReturn(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open();
        h.assertTrue(f.lease.menus.visible() && f.actor.containerMenu instanceof ChestMenu, "native chest belongs to proxy");
        h.runAfterDelay(2, () -> {
            h.assertTrue(!f.actor.hasControlInput(), "menu ignores movement heartbeats");
            h.assertTrue(f.click(1, 0, 1, ClickType.PICKUP), "right click splits native stack");
            h.assertTrue(f.actor.containerMenu.getCarried().getCount() == 4 && f.chest.getItem(0).getCount() == 3, "native half-stack split");
        });
        h.runAfterDelay(4, () -> {
            var snapshot = f.lease.menus.snapshot();
            int destination = -1;
            for (int i = 0; i < snapshot.slots().size(); i++) if (snapshot.slots().get(i).inventoryIndex() == 1) destination = i;
            h.assertTrue(destination >= 0 && f.click(2, destination, 0, ClickType.PICKUP), "place into proxy inventory");
            h.assertTrue(f.actor.getInventory().getItem(1).getCount() == 4, "four diamonds placed in proxy inventory");
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(f.click(3, 0, 0, ClickType.PICKUP), "pick remaining stack");
            f.manager.controls().release(f.owner, f.lease.token);
            h.assertTrue(f.diamonds(f.actor) == 7 && f.actor.inventoryMenu.getCarried().isEmpty(), "close returns cursor to proxy exactly once");
            f.manager.controls().release(f.owner, f.lease.token);
            h.assertTrue(f.diamonds(f.actor) == 7 && f.owner.getInventory().save(new net.minecraft.nbt.ListTag()).equals(f.ownerInventory), "repeat release never returns items to owner or duplicates them"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void forgedStaleAndReplayedClicksAreRejected(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open();
        h.runAfterDelay(2, () -> {
            var s = f.lease.menus.snapshot(); var controls = f.manager.controls();
            h.assertTrue(!controls.menuClick(f.owner, new PigmeeMenuClickPacket(UUID.randomUUID(), s.menuToken(), s.revision(), 1, 0, 0, 0)), "wrong lease token");
            h.assertTrue(!controls.menuClick(new Principal(f.level), f.packet(s, 1, 0, 0, ClickType.PICKUP)), "other controller");
            h.assertTrue(!controls.menuClick(f.owner, new PigmeeMenuClickPacket(s.token(), UUID.randomUUID(), s.revision(), 1, 0, 0, 0)), "wrong menu generation");
            h.assertTrue(!controls.menuClick(f.owner, new PigmeeMenuClickPacket(s.token(), s.menuToken(), s.revision() + 1, 1, 0, 0, 0)), "wrong revision");
            h.assertTrue(!f.click(1, -2, 0, ClickType.PICKUP), "invalid negative slot");
            h.assertTrue(!f.click(1, 999, 0, ClickType.PICKUP), "out-of-bounds slot");
            h.assertTrue(!f.click(1, 0, 99, ClickType.PICKUP), "invalid button");
            h.assertTrue(!controls.menuClick(f.owner, new PigmeeMenuClickPacket(s.token(), s.menuToken(), s.revision(), 1, 0, 0, 999)), "unknown click type");
            h.assertTrue(!f.click(1, 0, 2, ClickType.CLONE), "survival proxy cannot clone");
            h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "valid request accepted after denied inputs");
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(!f.click(1, 0, 0, ClickType.PICKUP), "replayed sequence with fresh revision rejected");
            h.assertTrue(f.actor.containerMenu.getCarried().getCount() == 7 && f.chest.getItem(0).isEmpty(), "only one pickup occurred"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void externalInventoryChangeInvalidatesRevision(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open(); var old = f.lease.menus.snapshot();
        h.runAfterDelay(2, () -> {
            f.chest.setItem(0, new ItemStack(Items.DIAMOND, 11));
            h.assertTrue(!f.manager.controls().menuClick(f.owner, f.packet(old, 1, 0, 0, ClickType.PICKUP)), "external change invalidates old snapshot before click");
            h.assertTrue(f.actor.containerMenu.getCarried().isEmpty() && f.chest.getItem(0).getCount() == 11, "stale click causes no transfer");
            h.assertTrue(f.click(2, 0, 0, ClickType.PICKUP) && f.actor.containerMenu.getCarried().getCount() == 11, "fresh snapshot transfers current count");
            f.level.setBlockAndUpdate(f.target, Blocks.AIR.defaultBlockState());
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(!f.lease.menus.visible() && f.actor.containerMenu == f.actor.inventoryMenu
                    && f.diamonds(f.actor) == 11, "removed chest closes native menu and settles cursor once"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void reopenedMenuRejectsSameNativeWindowId(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open(); var old = f.lease.menus.snapshot(); int id = f.actor.containerMenu.containerId;
        h.runAfterDelay(2, () -> {
            f.lease.menus.close(); f.actor.containerMenu = ChestMenu.threeRows(id, f.actor.getInventory(), f.chest); f.lease.menus.adopt();
            h.assertTrue(f.actor.containerMenu.containerId == id && !f.lease.menus.snapshot().menuToken().equals(old.menuToken()), "generation changes even if native window number is reused");
            h.assertTrue(!f.manager.controls().menuClick(f.owner, f.packet(old, 1, 0, 0, ClickType.PICKUP)), "old window cannot pick up new items");
            try {
                var revision = PigmeeMenuBridge.class.getDeclaredField("revision"); revision.setAccessible(true); revision.setInt(f.lease.menus, Integer.MAX_VALUE);
            } catch (ReflectiveOperationException error) { throw new AssertionError(error); }
            var maximum = f.lease.menus.snapshot();
            h.assertTrue(f.click(2, 0, 0, ClickType.PICKUP), "native click at maximum revision");
            h.assertTrue(f.lease.menus.snapshot().revision() == 0 && !f.lease.menus.snapshot().menuToken().equals(maximum.menuToken()), "revision rollover creates a fresh generation"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void dormantSnapshotSettlesCursorOnce(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open();
        h.runAfterDelay(2, () -> {
            h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "cursor holds proxy items"); f.manager.deactivate(f.actor.getUUID());
            var restored = f.manager.activate(f.actor.getUUID());
            h.assertTrue(f.diamonds(restored) == 7 && restored.inventoryMenu.getCarried().isEmpty(), "dormant snapshot stores returned cursor once");
            h.assertTrue(f.owner.getInventory().save(new net.minecraft.nbt.ListTag()).equals(f.ownerInventory), "owner never receives proxy cursor"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void deathSettlesCursorIntoNativeDrops(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open();
        var chunk = new net.minecraft.world.level.ChunkPos(f.base);
        var area = new java.util.ArrayList<net.minecraft.world.level.ChunkPos>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            var next = new net.minecraft.world.level.ChunkPos(chunk.x + x, chunk.z + z); area.add(next); f.level.setChunkForced(next.x, next.z, true);
        }
        h.startSequence().thenIdle(2).thenWaitUntil(() -> {
            for (var next : area) h.assertTrue(f.level.isPositionEntityTicking(new BlockPos(next.getMinBlockX() + 8, 100, next.getMinBlockZ() + 8)), "death drop area is natively entity ticking");
        }).thenExecute(() -> {
            h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "cursor pickup before death");
            h.assertTrue(f.actor.containerMenu.getCarried().getCount() == 7, "native cursor contains all diamonds before death");
            f.actor.hurt(f.level.damageSources().genericKill(), 1000);
        }).thenWaitUntil(() -> h.assertTrue(f.dropped(Items.DIAMOND) == 7 && f.manager.death(f.actor.getUUID()) != null,
                        "seven death drops become queryable after settlement: count=" + f.dropped(Items.DIAMOND)))
                .thenExecute(() -> {
                    for (var next : area) f.level.setChunkForced(next.x, next.z, false);
                    h.assertTrue(f.manager.death(f.actor.getUUID()) != null && !f.manager.controls().isCurrent(f.owner, f.lease.token)
                            && f.diamonds(f.actor) == 0 && f.actor.containerMenu.getCarried().isEmpty(), "death tombstone, released lease and settled native cursor"); f.finish();
                });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void oversizedMenusAndSnapshotsAreBounded(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat();
        f.actor.containerMenu = new TestMenu(f.actor, new SimpleContainer(129), null);
        f.lease.menus.adopt();
        h.assertTrue(!f.lease.menus.visible() && f.actor.containerMenu == f.actor.inventoryMenu, "oversized native menu closes without leaving invisible cursor");
        var buffer = new net.minecraft.network.RegistryFriendlyByteBuf(io.netty.buffer.Unpooled.buffer(), f.level.registryAccess());
        try {
            buffer.writeUUID(f.lease.token); buffer.writeUUID(UUID.randomUUID()); buffer.writeBoolean(true); buffer.writeVarInt(1);
            buffer.writeVarInt(-1); buffer.writeByte(PigmeeMenuStatePacket.NONE);
            net.minecraft.network.chat.ComponentSerialization.TRUSTED_STREAM_CODEC.encode(buffer, net.minecraft.network.chat.Component.empty()); buffer.writeVarInt(129);
            boolean rejected = false;
            try { PigmeeMenuStatePacket.STREAM_CODEC.decode(buffer); } catch (io.netty.handler.codec.DecoderException expected) { rejected = true; }
            h.assertTrue(rejected, "wire snapshot rejects oversized count before allocation");
        } finally { buffer.release(); }
        f.actor.containerMenu = new TestMenu(f.actor, new SimpleContainer(1), null) {
            @Override public boolean stillValid(Player player) { f.manager.controls().release(f.owner, f.lease.token); return true; }
        };
        f.lease.menus.adopt();
        h.assertTrue(!f.manager.controls().isCurrent(f.owner, f.lease.token) && !f.lease.menus.visible(), "native menu validity callback can revoke without resurrecting stale snapshot");
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeSlotStopDefersSnapshotUntilClickReturns(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); var inventory = new SimpleContainer(new ItemStack(Items.DIAMOND, 7));
        f.actor.containerMenu = new TestMenu(f.actor, inventory, () -> f.manager.deactivate(f.actor.getUUID())); f.lease.menus.adopt();
        h.runAfterDelay(2, () -> h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "native slot callback requests stop"));
        h.runAfterDelay(4, () -> {
            h.assertTrue(f.manager.active(f.actor.getUUID()) == null, "stop settled after native click");
            var restored = f.manager.activate(f.actor.getUUID());
            h.assertTrue(f.diamonds(restored) == 7 && restored.inventoryMenu.getCarried().isEmpty() && inventory.getItem(0).isEmpty(), "post-click snapshot has one inventory copy and no cursor replay"); f.finish();
        });
    }

    static final class Fixture {
        final GameTestHelper h; final ServerLevel level; final PigmeeActorManager manager;
        final ServerPlayer owner; final PigmeeServerPlayer actor; final PigmeeControlLeases.Lease lease;
        final BlockPos base, target; final ChestBlockEntity chest; final net.minecraft.nbt.ListTag ownerInventory;
        int inputSequence; boolean finished;
        Fixture(GameTestHelper h) { this(h, PigmeeVariant.NORMAL); }
        Fixture(GameTestHelper h, PigmeeVariant variant) {
            this.h = h; level = h.getLevel(); manager = PigmeeWorkstationRuntime.manager(level.getServer());
            base = new BlockPos(32000 + 64 * nextFixture++, 100, 32000); target = base.south(2).above();
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 4; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            level.setBlockAndUpdate(target, Blocks.CHEST.defaultBlockState()); chest = (ChestBlockEntity) level.getBlockEntity(target); chest.setItem(0, new ItemStack(Items.DIAMOND, 7));
            owner = new Principal(level); owner.moveTo(base.getX() + .5, 100, base.getZ() - 2.5, 0, 0);
            actor = manager.activate(manager.prepare(owner.getUUID(), level, new Vec3(base.getX() + .5, 100, base.getZ() + .5), 0, variant).id);
            actor.getInventory().setItem(0, new ItemStack(Items.STONE, 3));
            owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get())); owner.getInventory().setItem(1, new ItemStack(Items.STICK, 19));
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor); ownerInventory = owner.getInventory().save(new net.minecraft.nbt.ListTag());
            lease = manager.controls().acquire(owner, actor.getUUID());
        }
        void heartbeat() { h.onEachTick(() -> { if (!finished) manager.controls().input(owner, lease.token, inputSequence++, 1, 0, 0); }); }
        void open() { h.assertTrue(manager.controls().action(owner, lease.token, 0, PigmeeNativeActions.USE_MAIN, 0, 0, 0), "native chest use accepted"); }
        PigmeeMenuClickPacket packet(PigmeeMenuStatePacket state, int seq, int slot, int button, ClickType kind) { return new PigmeeMenuClickPacket(state.token(), state.menuToken(), state.revision(), seq, slot, button, kind.ordinal()); }
        boolean click(int seq, int slot, int button, ClickType kind) { return manager.controls().menuClick(owner, packet(lease.menus.snapshot(), seq, slot, button, kind)); }
        int inventorySlot(int index) {
            var slots = lease.menus.snapshot().slots();
            for (int i = 0; i < slots.size(); i++) if (slots.get(i).inventoryIndex() == index) return i;
            throw new AssertionError("missing proxy inventory index " + index);
        }
        int dropped(net.minecraft.world.item.Item item) {
            return level.getEntitiesOfClass(ItemEntity.class, new AABB(base).inflate(24)).stream()
                    .filter(e -> e.getItem().is(item)).mapToInt(e -> e.getItem().getCount()).sum();
        }
        int diamonds(PigmeeServerPlayer p) { return p.getInventory().items.stream().filter(i -> i.is(Items.DIAMOND)).mapToInt(ItemStack::getCount).sum(); }
        void finish() { finished = true; manager.deactivate(actor.getUUID()); h.succeed(); }
    }
    static class TestMenu extends AbstractContainerMenu {
        TestMenu(PigmeeServerPlayer actor, SimpleContainer container, Runnable onTake) {
            super(null, 1);
            for (int i = 0; i < container.getContainerSize(); i++) addSlot(new Slot(container, i, 0, 0) {
                @Override public void onTake(Player player, ItemStack stack) { super.onTake(player, stack); if (onTake != null) onTake.run(); }
            });
        }
        @Override public ItemStack quickMoveStack(Player p, int slot) { return ItemStack.EMPTY; }
        @Override public boolean stillValid(Player p) { return true; }
    }
    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) { super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "MenuQA"), ClientInformation.createDefault()); }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}
