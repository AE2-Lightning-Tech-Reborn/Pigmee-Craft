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

import com.moakiee.pigmeecraft.workstation.PigmeeMenuGameTests.Fixture;
import com.moakiee.pigmeecraft.workstation.PigmeeMenuGameTests.TestMenu;

@GameTestHolder("pigmeecraft_pigmee_menu_interactions")
@PrefixGameTestTemplate(false)
public final class PigmeeMenuInteractionTests {
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void quickMoveHotbarOffhandSwapAndNativeThrow(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open();
        h.runAfterDelay(2, () -> {
            h.assertTrue(f.click(1, 0, 0, ClickType.QUICK_MOVE) && f.diamonds(f.actor) == 7 && f.chest.getItem(0).isEmpty(), "native shift transfer moves all seven to proxy");
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(f.click(2, f.inventorySlot(8), 0, ClickType.SWAP), "native hotbar swap");
            h.assertTrue(f.actor.getInventory().getItem(0).is(Items.DIAMOND) && f.actor.getInventory().getItem(8).is(Items.STONE), "hotbar exchange uses actor inventory");
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(f.click(3, f.inventorySlot(0), 40, ClickType.SWAP), "native offhand swap");
            h.assertTrue(f.actor.getOffhandItem().getCount() == 7 && f.actor.getInventory().getItem(0).isEmpty(), "seven diamonds moved to offhand");
        });
        h.runAfterDelay(8, () -> h.assertTrue(f.click(4, f.inventorySlot(0), 40, ClickType.SWAP), "return offhand to hotbar"));
        h.runAfterDelay(10, () -> h.assertTrue(f.click(5, f.inventorySlot(0), 0, ClickType.THROW) && f.diamonds(f.actor) == 6, "Q drops one native item"));
        h.runAfterDelay(12, () -> {
            h.assertTrue(f.click(6, f.inventorySlot(0), 1, ClickType.THROW) && f.diamonds(f.actor) == 0, "shift Q drops remaining six");
            h.assertTrue(f.dropped(Items.DIAMOND) == 7 && f.owner.getInventory().save(new net.minecraft.nbt.ListTag()).equals(f.ownerInventory), "exact native drops and separate owner inventory"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeInventoryCraftingConsumesInputsOnce(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat();
        h.assertTrue(f.manager.controls().action(f.owner, f.lease.token, 0, PigmeeNativeActions.RELEASE_USE, 0, 0, 0), "release use allowed");
        h.assertTrue(f.manager.controls().action(f.owner, f.lease.token, 1, PigmeeNativeActions.OPEN_INVENTORY, 0, 0, 0), "release does not block inventory opening in same tick");
        f.actor.inventoryMenu.getSlot(1).set(new ItemStack(Items.OAK_LOG, 2));
        h.runAfterDelay(2, () -> {
            h.assertTrue(f.actor.inventoryMenu.getSlot(0).getItem().is(Items.OAK_PLANKS), "server native recipe output exists");
            h.assertTrue(f.click(2, 0, 0, ClickType.PICKUP) && f.actor.inventoryMenu.getCarried().getCount() == 4
                    && f.actor.inventoryMenu.getSlot(1).getItem().getCount() == 1, "taking output consumes one log");
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(f.click(3, 0, 0, ClickType.QUICK_MOVE) && f.actor.inventoryMenu.getSlot(1).getItem().isEmpty(), "shift craft consumes final log");
            f.manager.controls().release(f.owner, f.lease.token);
            int planks = f.actor.getInventory().items.stream().filter(i -> i.is(Items.OAK_PLANKS)).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(planks == 8 && f.actor.inventoryMenu.getCarried().isEmpty() && f.actor.inventoryMenu.getSlot(0).getItem().isEmpty(), "two logs yield eight planks with settled native cursor"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void cloneUsesProxyCreativeAuthority(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open(); f.owner.getAbilities().instabuild = true;
        h.assertTrue(f.owner.hasInfiniteMaterials(), "controller has native infinite material privilege");
        h.runAfterDelay(2, () -> {
            h.assertTrue(!f.click(1, 0, 2, ClickType.CLONE), "creative controller cannot clone for survival proxy");
            f.actor.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            h.assertTrue(f.click(1, 0, 2, ClickType.CLONE) && f.actor.containerMenu.getCarried().getCount() == 64 && f.chest.getItem(0).getCount() == 7, "creative proxy receives native max stack clone");
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(f.click(2, -999, 1, ClickType.PICKUP) && f.actor.containerMenu.getCarried().getCount() == 63 && f.dropped(Items.DIAMOND) == 1, "right click outside drops one cursor item");
        });
        h.runAfterDelay(6, () -> {
            h.assertTrue(f.click(3, -999, 0, ClickType.PICKUP) && f.actor.containerMenu.getCarried().isEmpty() && f.dropped(Items.DIAMOND) == 64, "left click outside drops remaining cursor once"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void requestFloodDoesNotExecuteOrRenewLease(GameTestHelper h) {
        var f = new Fixture(h); f.open();
        h.runAfterDelay(2, () -> {
            for (int i = 0; i < 8; i++) h.assertTrue(!f.click(1, 999, 0, ClickType.PICKUP), "invalid request rejected");
            h.assertTrue(!f.click(1, 0, 0, ClickType.PICKUP) && f.chest.getItem(0).getCount() == 7, "ninth request in same tick is bounded");
        });
        h.runAfterDelay(4, () -> {
            h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "request budget recovers next tick");
            h.assertTrue(!f.click(2, -999, 0, ClickType.PICKUP), "only one actual menu action per tick");
        });
        h.runAfterDelay(42, () -> {
            h.assertTrue(!f.manager.controls().isCurrent(f.owner, f.lease.token) && f.diamonds(f.actor) == 7 && !f.lease.menus.visible(), "clicks never renew heartbeat and timeout settles cursor"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void fullInventoryAndMenuRangeSettleCursor(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open();
        h.runAfterDelay(2, () -> {
            for (int i = 0; i < 36; i++) f.actor.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
            f.lease.menus.refresh(); h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "pickup with full inventory");
            for (int x = 10; x <= 15; x++) for (int z = -3; z <= 4; z++) {
                f.level.setBlockAndUpdate(f.base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) f.level.setBlockAndUpdate(f.base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            f.actor.teleportTo(f.base.getX() + 12.5, 100, f.base.getZ() + .5);
        });
        h.startSequence().thenIdle(4).thenWaitUntil(() -> h.assertTrue(f.dropped(Items.DIAMOND) == 7,
                "native dropped cursor becomes queryable: count=" + f.dropped(Items.DIAMOND))).thenExecute(() -> {
            h.assertTrue(f.manager.controls().isCurrent(f.owner, f.lease.token) && !f.lease.menus.visible(), "native chest range closes menu while local control stays valid");
            h.assertTrue(f.dropped(Items.DIAMOND) == 7 && f.actor.inventoryMenu.getCarried().isEmpty(), "full inventory drops native cursor once"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void inventoryHookRevocationPreventsTransfer(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); f.open();
        java.util.function.Consumer<net.neoforged.neoforge.event.ItemStackedOnOtherEvent> hook = event -> {
            if (event.getPlayer() == f.actor) f.manager.controls().release(f.owner, f.lease.token);
        };
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(hook);
        h.runAfterDelay(2, () -> {
            try {
                h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "inventory hook entered");
                h.assertTrue(!f.manager.controls().isCurrent(f.owner, f.lease.token) && !f.lease.menus.visible()
                        && f.chest.getItem(0).getCount() == 7 && f.diamonds(f.actor) == 0, "hook revocation prevents vanilla transfer after event returns");
            } finally { net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(hook); }
            f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void slotRevocationDefersCursorSettlement(GameTestHelper h) {
        var f = new Fixture(h); f.heartbeat(); var inventory = new SimpleContainer(new ItemStack(Items.DIAMOND, 7));
        boolean[] renewalRejected = {false};
        var nativeMenu = new TestMenu(f.actor, inventory, null) {
            @Override public void removed(Player player) {
                super.removed(player);
                try { f.manager.controls().acquire(f.owner, f.actor.getUUID()); }
                catch (IllegalStateException expected) { renewalRejected[0] = true; }
            }
        };
        nativeMenu.slots.set(0, new Slot(inventory, 0, 0, 0) {
            @Override public boolean mayPickup(Player player) { f.manager.controls().release(f.owner, f.lease.token); return true; }
        });
        f.actor.containerMenu = nativeMenu; f.lease.menus.adopt();
        h.runAfterDelay(2, () -> {
            h.assertTrue(f.click(1, 0, 0, ClickType.PICKUP), "slot callback entered");
            h.assertTrue(!f.manager.controls().isCurrent(f.owner, f.lease.token) && f.actor.containerMenu == f.actor.inventoryMenu
                    && nativeMenu.getCarried().isEmpty() && inventory.getItem(0).isEmpty() && f.diamonds(f.actor) == 7
                    && renewalRejected[0], "native callback finishes transfer and revoked cursor settles once; closing callback cannot renew mid-action"); f.finish();
        });
    }

}
