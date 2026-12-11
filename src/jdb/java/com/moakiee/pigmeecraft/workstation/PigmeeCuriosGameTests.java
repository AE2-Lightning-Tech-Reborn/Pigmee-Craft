package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.type.capability.ICurio;
import top.theillusivec4.curios.common.inventory.CurioStacksHandler;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;

@GameTestHolder("pigmeecraft_pigmee_curios")
@PrefixGameTestTemplate(false)
public final class PigmeeCuriosGameTests {
    @GameTest(template = "empty", timeoutTicks = 120)
    public static void optionalMenuKeepsNativeInventoryAvailable(GameTestHelper helper) {
        var f = new Fixture(helper, 0);
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            f.action(PigmeeControlActionPacket.OPEN_CURIOS);
            boolean loaded = ModList.get().isLoaded("curios");
            helper.assertTrue(f.lease.menus.visible() == loaded
                    && f.lease.actionResult.equals(loaded ? "menu_opened" : "curios_unavailable"), "optional menu reports actual availability");
        }).thenIdle(2).thenExecute(() -> {
            f.action(PigmeeNativeActions.OPEN_INVENTORY);
            helper.assertTrue(f.lease.menus.visible() && f.actor.containerMenu == f.actor.inventoryMenu, "base inventory remains usable");
            f.close();
        }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 140)
    public static void nativeCurioClickRulesAndEffectLifecycle(GameTestHelper helper) {
        if (!ModList.get().isLoaded("curios")) { helper.succeed(); return; }
        var f = new Fixture(helper, 1);
        var flying = PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get();
        f.actor.getInventory().setItem(0, flying.getDefaultInstance());
        f.actor.getInventory().setItem(1, Items.DIAMOND.getDefaultInstance());
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            f.action(PigmeeControlActionPacket.OPEN_CURIOS);
            helper.assertTrue(f.actor.containerMenu instanceof CuriosContainer, "real Curios container");
        }).thenIdle(2).thenExecute(() -> f.click(f.slot(1), ClickType.PICKUP))
                .thenIdle(2).thenExecute(() -> {
                    f.click(46, ClickType.PICKUP);
                    helper.assertTrue(f.actor.containerMenu.getSlot(46).getItem().isEmpty()
                            && f.actor.containerMenu.getCarried().is(Items.DIAMOND), "head slot rejects a diamond");
                }).thenIdle(2).thenExecute(() -> f.click(f.slot(1), ClickType.PICKUP))
                .thenIdle(2).thenExecute(() -> f.click(f.slot(0), ClickType.PICKUP))
                .thenIdle(2).thenExecute(() -> f.click(46, ClickType.PICKUP))
                .thenWaitUntil(() -> helper.assertTrue(f.actor.mayFly() && PigmeeEquipment.isWearingFlyingPigmee(f.actor),
                        "ticking the functional head slot grants flight"))
                .thenExecute(() -> {
                    var head = CuriosApi.getCuriosInventory(f.actor).orElseThrow().getStacksHandler("head").orElseThrow();
                    head.getActiveStates().set(0, false);
                }).thenWaitUntil(() -> helper.assertTrue(!f.actor.mayFly()
                        && !PigmeeEquipment.isWearingFlyingPigmee(f.actor), "disabled head slot revokes flight"))
                .thenExecute(() -> CuriosApi.getCuriosInventory(f.actor).orElseThrow()
                        .getStacksHandler("head").orElseThrow().getActiveStates().set(0, true))
                .thenWaitUntil(() -> helper.assertTrue(f.actor.mayFly(), "re-enabled head slot grants flight"))
                .thenExecute(() -> f.action(PigmeeNativeActions.CLOSE_MENU))
                .thenIdle(2).thenExecute(() -> {
                    f.action(PigmeeControlActionPacket.TOGGLE_FLIGHT);
                    helper.assertTrue(f.actor.getAbilities().flying && !f.owner.mayFly(), "only the equipped survival body flies");
                }).thenIdle(2).thenExecute(() -> f.action(PigmeeControlActionPacket.OPEN_CURIOS))
                .thenIdle(2).thenExecute(() -> f.click(46, ClickType.PICKUP))
                .thenWaitUntil(() -> helper.assertTrue(!f.actor.mayFly() && !f.actor.getAbilities().flying,
                        "unequipping via menu revokes permission and stops active flight"))
                .thenExecute(() -> {
                    f.close();
                    helper.assertTrue(f.actor.getInventory().countItem(flying) == 1, "menu close returns curio cursor exactly once");
                }).thenSucceed();
    }

    @GameTest(batch = "curios_pages", template = "empty", timeoutTicks = 120)
    public static void nativePagesAndCosmeticSlotsInvalidateQueuedClicks(GameTestHelper helper) {
        if (!ModList.get().isLoaded("curios")) { helper.succeed(); return; }
        var f = new Fixture(helper, 2);
        var inventory = CuriosApi.getCuriosInventory(f.actor).orElseThrow();
        var head = new CurioStacksHandler(inventory, "head", 50, true, true, true, ICurio.DropRule.DEFAULT);
        inventory.setCurios(java.util.Map.of("head", head));
        var flying = PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get();
        f.actor.getInventory().setItem(0, flying.getDefaultInstance());
        helper.startSequence().thenIdle(5).thenExecute(() -> {
            f.action(PigmeeControlActionPacket.OPEN_CURIOS);
            helper.assertTrue(((CuriosContainer) f.actor.containerMenu).totalPages > 1, "real Curios paging is enabled");
        }).thenIdle(2).thenExecute(() -> {
            var old = f.lease.menus.snapshot();
            f.action(PigmeeNativeActions.CATALOG_NEXT);
            helper.assertTrue(!f.lease.menus.snapshot().menuToken().equals(old.menuToken())
                    && ((CuriosContainer) f.actor.containerMenu).currentPage == 1, "page switch changes menu generation");
            helper.assertTrue(!f.click(old, 46, ClickType.PICKUP), "former page cannot change the new page");
        }).thenIdle(2).thenExecute(() -> f.action(PigmeeNativeActions.CATALOG_PREVIOUS))
                .thenIdle(2).thenExecute(() -> {
                    var old = f.lease.menus.snapshot();
                    f.action(PigmeeControlActionPacket.OPEN_CURIOS);
                    helper.assertTrue(((CuriosContainer) f.actor.containerMenu).isViewingCosmetics
                            && !f.lease.menus.snapshot().menuToken().equals(old.menuToken()), "functional and cosmetic views have distinct tokens");
                    helper.assertTrue(!f.click(old, 46, ClickType.PICKUP), "functional view click cannot target cosmetics");
                }).thenIdle(2).thenExecute(() -> f.click(f.slot(0), ClickType.PICKUP))
                .thenIdle(2).thenExecute(() -> f.click(46, ClickType.PICKUP))
                .thenIdle(4).thenExecute(() -> {
                    var equipped = CuriosApi.getCuriosInventory(f.actor).orElseThrow().getStacksHandler("head").orElseThrow();
                    helper.assertTrue(equipped.getCosmeticStacks().getStackInSlot(0).is(flying) && equipped.getStacks().getStackInSlot(0).isEmpty()
                            && !PigmeeEquipment.isWearingFlyingPigmee(f.actor) && !f.actor.mayFly(), "cosmetic item renders in its own slot without flight");
                    f.manager.controls().closeReloadedMenus();
                    helper.assertTrue(!f.lease.menus.visible() && f.actor.containerMenu == f.actor.inventoryMenu, "datapack sync closes obsolete slot layout");
                    f.close();
                }).thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void deathInvokesCuriosDropRulesOnce(GameTestHelper helper) {
        if (!ModList.get().isLoaded("curios")) { helper.succeed(); return; }
        var f = new Fixture(helper, 3);
        var flying = PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get();
        var cosmetic = PigmeeFumos.PIGMEE_FUMO_ITEM.get();
        var center = f.actor.chunkPosition();
        var dropArea = new java.util.ArrayList<ChunkPos>();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                var chunk = new ChunkPos(center.x + x, center.z + z);
                if (f.level.setChunkForced(chunk.x, chunk.z, true)) dropArea.add(chunk);
            }
        }
        helper.startSequence().thenWaitUntil(() -> {
            for (var chunk : dropArea) {
                var pos = new BlockPos(chunk.getMiddleBlockX(), f.actor.getBlockY(), chunk.getMiddleBlockZ());
                helper.assertTrue(f.level.isPositionEntityTicking(pos), "drop area is entity ticking");
            }
        }).thenExecute(() -> {
            var head = CuriosApi.getCuriosInventory(f.actor).orElseThrow().getStacksHandler("head").orElseThrow();
            head.getStacks().setStackInSlot(0, flying.getDefaultInstance());
            head.getCosmeticStacks().setStackInSlot(0, cosmetic.getDefaultInstance());
            var keep = f.level.getGameRules().getRule(GameRules.RULE_KEEPINVENTORY);
            boolean before = keep.get();
            keep.set(false, f.level.getServer());
            try {
                f.actor.hurt(f.level.damageSources().genericKill(), 200);
                f.actor.die(f.level.damageSources().genericKill());
            } finally {
                keep.set(before, f.level.getServer());
            }
            helper.assertTrue(f.actor.deathSettled(), "native death settled");
            helper.assertTrue(head.getStacks().getStackInSlot(0).isEmpty() && head.getCosmeticStacks().getStackInSlot(0).isEmpty(),
                    "Curios cleared both slots");
        }).thenWaitUntil(() -> {
            // Native drops may become queryable on a later chunk tick.
            var drops = f.level.getEntitiesOfClass(ItemEntity.class, f.actor.getBoundingBox().inflate(4));
            int functionalCount = drops.stream().filter(item -> item.getItem().is(flying)).mapToInt(item -> item.getItem().getCount()).sum();
            int cosmeticCount = drops.stream().filter(item -> item.getItem().is(cosmetic)).mapToInt(item -> item.getItem().getCount()).sum();
            helper.assertTrue(functionalCount == 1 && cosmeticCount == 1 && f.manager.death(f.actor.getUUID()) != null,
                    "one of each Curios item at the body: functional=" + functionalCount + " cosmetic=" + cosmeticCount);
        }).thenExecute(() -> {
            for (var chunk : dropArea) f.level.setChunkForced(chunk.x, chunk.z, false);
            f.close();
        }).thenSucceed();
    }

    private static final class Fixture {
        final GameTestHelper helper;
        final ServerLevel level;
        final PigmeeActorManager manager;
        final ServerPlayer owner;
        final PigmeeServerPlayer actor;
        final PigmeeControlLeases.Lease lease;
        final ListTag ownerInventory;
        int sequence;

        Fixture(GameTestHelper helper, int index) {
            this.helper = helper;
            level = helper.getLevel();
            manager = PigmeeWorkstationRuntime.manager(level.getServer());
            var base = new BlockPos(70720 + index * 32, 100, 70720);
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y <= 3; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            owner = new ServerPlayer(level.getServer(), level, new GameProfile(UUID.randomUUID(), "CuriosQA"), ClientInformation.createDefault()) {
                @Override public BlockPos adjustSpawnLocation(ServerLevel world, BlockPos pos) { return pos; }
            };
            owner.moveTo(base.getX() + .5, 100, base.getZ() - 2.5, 0, 0);
            owner.getInventory().setItem(0, PigmeeItems.PIGMEE_REMOTE_CONTROL.get().getDefaultInstance());
            owner.getInventory().setItem(1, new ItemStack(Items.EMERALD, 19));
            actor = manager.create(owner.getUUID(), level, Vec3.atBottomCenterOf(base), 0);
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
            ownerInventory = owner.getInventory().save(new ListTag());
            lease = manager.controls().acquire(owner, actor.getUUID());
        }

        void action(int action) {
            helper.assertTrue(manager.controls().action(owner, lease.token, sequence++, action, 0, 0, 0), "action accepted");
        }

        int slot(int inventoryIndex) {
            var slots = lease.menus.snapshot().slots();
            for (int i = 0; i < slots.size(); i++) if (slots.get(i).inventoryIndex() == inventoryIndex) return i;
            helper.fail("Missing inventory slot " + inventoryIndex);
            return -1;
        }

        boolean click(PigmeeMenuStatePacket state, int slot, ClickType type) {
            return manager.controls().menuClick(owner, new PigmeeMenuClickPacket(state.token(), state.menuToken(),
                    state.revision(), sequence++, slot, 0, type.ordinal()));
        }

        void click(int slot, ClickType type) {
            helper.assertTrue(click(lease.menus.snapshot(), slot, type), "native click accepted");
        }

        void close() {
            manager.controls().release(owner, lease.token);
            helper.assertTrue(owner.getInventory().save(new ListTag()).equals(ownerInventory) && owner.getHealth() == 20,
                    "operator inventory and health stay separate");
            if (actor.isAlive()) manager.deactivate(actor.getUUID());
        }
    }
}
