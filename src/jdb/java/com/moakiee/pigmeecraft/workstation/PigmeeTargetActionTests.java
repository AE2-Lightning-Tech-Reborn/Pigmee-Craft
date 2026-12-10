package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_target_actions")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeTargetActionTests {
    private static final Map<UUID, Consumer<PlayerInteractEvent.RightClickBlock>> BLOCK = new HashMap<>();
    @SubscribeEvent public static void block(PlayerInteractEvent.RightClickBlock event) { var hook = BLOCK.get(event.getEntity().getUUID()); if (hook != null) hook.accept(event); }

    private static final class Fixture {
        final GameTestHelper h; final PigmeeActorManager manager; final PigmeeCommandDispatcher dispatcher;
        final UUID owner = UUID.randomUUID(); final PigmeeServerPlayer actor; final JsonObject lease; final BlockPos target;
        Fixture(GameTestHelper h, int position) {
            this.h = h; manager = PigmeeWorkstationRuntime.manager(h.getLevel().getServer()); dispatcher = manager.commands();
            actor = PigmeeCommandGameTests.actor(h, owner, position); target = actor.blockPosition().north(2);
            lease = dispatcher.execute(owner, PigmeeCommandGameTests.request(dispatcher, "pigmee.acquire", actor.getUUID()));
        }
        JsonObject request(String operation) { return PigmeeCommandGameTests.controlled(dispatcher, operation, actor.getUUID(), lease); }
        JsonObject target(String operation) {
            var request = request(operation); request.addProperty("dimension", actor.level().dimension().location().toString());
            request.addProperty("x", target.getX()); request.addProperty("y", target.getY()); request.addProperty("z", target.getZ()); request.addProperty("face", "south"); return request;
        }
        JsonObject execute(JsonObject request) { return dispatcher.execute(owner, request); }
        void expect(JsonObject response, String state) { h.assertTrue(PigmeeCommandGameTests.status(response).equals(state), "expected " + state + ": " + response); }
        JsonObject task(JsonObject started) { var request = request("pigmee.task_status"); request.add("task_id", started.get("task_id")); return execute(request); }
        int diamonds(SimpleContainer container) {
            int count = 0; for (var stack : actor.getInventory().items) if (stack.is(Items.DIAMOND)) count += stack.getCount();
            for (int i = 0; i < container.getContainerSize(); i++) if (container.getItem(i).is(Items.DIAMOND)) count += container.getItem(i).getCount();
            if (actor.containerMenu.getCarried().is(Items.DIAMOND)) count += actor.containerMenu.getCarried().getCount(); return count;
        }
        JsonObject transfer(JsonObject menu, int amount) {
            var request = request("pigmee.transfer"); request.add("menu_id", menu.get("menu_id")); request.add("window", menu.get("window")); request.add("revision", menu.get("revision"));
            request.addProperty("source_slot", 0); request.addProperty("destination_slot", 1); request.addProperty("amount", amount); return request;
        }
        void finish() { BLOCK.remove(actor.getUUID()); manager.deactivate(actor.getUUID()); h.succeed(); }
    }

    @GameTest(template = "empty", timeoutTicks = 70)
    public static void nativePlacementReplayAndParameterValidation(GameTestHelper h) {
        var f = new Fixture(h, 42008); h.getLevel().setBlockAndUpdate(f.target, Blocks.STONE.defaultBlockState()); f.actor.getInventory().setItem(0, new ItemStack(Items.STONE, 2));
        var request = f.target("pigmee.place"); request.addProperty("sneaking", true); var response = f.execute(request); f.expect(response, "COMPLETED");
        h.assertTrue(h.getLevel().getBlockState(f.target.south()).is(Blocks.STONE) && f.actor.getMainHandItem().getCount() == 1, "native placement consumes one actor block");
        h.assertTrue(f.execute(request).equals(response) && f.actor.getMainHandItem().getCount() == 1, "duplicate target request cannot place twice");
        h.runAtTickTime(5, () -> {
            var invalid = f.target("pigmee.place"); invalid.addProperty("budget_ticks", 1.5); f.expect(f.execute(invalid), "INVALID_REQUEST");
            h.assertTrue(f.actor.getMainHandItem().getCount() == 1, "all task parameters validated before item use");
            f.actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND));
        });
        h.runAtTickTime(10, () -> { h.getLevel().setBlockAndUpdate(f.target.south(), Blocks.AIR.defaultBlockState()); f.expect(f.execute(f.target("pigmee.place")), "INSUFFICIENT_ITEMS"); f.finish(); });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void occlusionFaceStateAndUnloadedRangeChecks(GameTestHelper h) {
        var f = new Fixture(h, 42200); h.getLevel().setBlockAndUpdate(f.target, Blocks.STONE.defaultBlockState()); f.actor.getInventory().setItem(0, new ItemStack(Items.STONE, 7));
        var request = f.target("pigmee.place"); request.addProperty("expected_state", Blocks.DIRT.defaultBlockState().toString()); f.expect(f.execute(request), "STALE_STATE");
        h.runAtTickTime(3, () -> { var reverse = f.target("pigmee.place"); reverse.addProperty("face", "north"); f.expect(f.execute(reverse), "TARGET_OCCLUDED"); });
        h.runAtTickTime(6, () -> {
            h.getLevel().setBlockAndUpdate(f.target.south(), Blocks.STONE.defaultBlockState()); h.getLevel().setBlockAndUpdate(f.target.south().above(), Blocks.STONE.defaultBlockState());
            f.expect(f.execute(f.target("pigmee.break")), "TARGET_OCCLUDED");
        });
        h.runAtTickTime(9, () -> {
            var distant = f.target("pigmee.place"); distant.addProperty("x", 29_999_000); int loaded = h.getLevel().getChunkSource().getLoadedChunksCount();
            f.expect(f.execute(distant), "OUT_OF_REACH"); h.assertTrue(loaded == h.getLevel().getChunkSource().getLoadedChunksCount() && f.actor.getMainHandItem().getCount() == 7, "rejected target loads no chunks and spends no materials"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void nativeMiningTaskConsumesOneDurabilityAndDrop(GameTestHelper h) {
        var f = new Fixture(h, 42408); f.actor.setNoGravity(false); h.getLevel().setBlockAndUpdate(f.target, Blocks.STONE.defaultBlockState()); f.actor.getInventory().setItem(0, new ItemStack(Items.STONE_PICKAXE));
        var request = f.target("pigmee.break"); var started = f.execute(request); f.expect(started, "RUNNING");
        h.assertTrue(f.execute(request).equals(started), "mining retry retains one task ID");
        h.runAtTickTime(35, () -> {
            f.expect(f.task(started), "COMPLETED"); h.assertTrue(h.getLevel().isEmptyBlock(f.target) && f.actor.getMainHandItem().getDamageValue() == 1, "native break completes once");
            int count = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(f.target).inflate(4)).stream().filter(entity -> entity.getItem().is(Items.COBBLESTONE)).mapToInt(entity -> entity.getItem().getCount()).sum();
            count += f.actor.getInventory().items.stream().filter(stack -> stack.is(Items.COBBLESTONE)).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(count == 1, "one original native drop or pickup"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void miningBudgetAndExplicitReleaseNeverFinishLater(GameTestHelper h) {
        var f = new Fixture(h, 43800); h.getLevel().setBlockAndUpdate(f.target, Blocks.STONE.defaultBlockState()); f.actor.getInventory().setItem(0, new ItemStack(Items.WOODEN_PICKAXE));
        var request = f.target("pigmee.break"); request.addProperty("budget_ticks", 5); var started = new JsonObject[]{f.execute(request)}; f.expect(started[0], "RUNNING");
        h.runAtTickTime(10, () -> { f.expect(f.task(started[0]), "TIMEOUT"); h.assertTrue(h.getLevel().getBlockState(f.target).is(Blocks.STONE), "bounded break timeout preserves target"); });
        h.runAtTickTime(15, () -> { started[0] = f.execute(f.target("pigmee.break")); f.expect(started[0], "RUNNING"); });
        h.runAtTickTime(20, () -> { var release = f.request("pigmee.break"); release.addProperty("mode", "release"); f.expect(f.execute(release), "COMPLETED"); f.expect(f.task(started[0]), "CANCELED"); });
        h.runAtTickTime(65, () -> { h.assertTrue(h.getLevel().getBlockState(f.target).is(Blocks.STONE) && f.actor.getMainHandItem().getDamageValue() == 0, "no delayed native completion after release"); f.finish(); });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void explicitToolInteractionUsesNativeBlockRules(GameTestHelper h) {
        var f = new Fixture(h, 44008);
        h.getLevel().setBlockAndUpdate(f.target, Blocks.LEVER.defaultBlockState().setValue(net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock.FACE, net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        var request = f.target("pigmee.interact"); request.addProperty("kind", "block"); request.addProperty("face", "up"); request.addProperty("hit_y", .2);
        f.expect(f.execute(request), "COMPLETED"); h.assertTrue(h.getLevel().getBlockState(f.target).getValue(net.minecraft.world.level.block.LeverBlock.POWERED), "explicit target toggles real native lever"); f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void transferCapacityAndStaleRevisionRejectBeforePickup(GameTestHelper h) {
        var f = new Fixture(h, 44200); var chest = new SimpleContainer(27); chest.setItem(0, new ItemStack(Items.DIAMOND, 7)); chest.setItem(1, new ItemStack(Items.DIAMOND, 63));
        f.actor.containerMenu = ChestMenu.threeRows(1, f.actor.getInventory(), chest); var menu = f.execute(f.request("pigmee.menu"));
        h.runAtTickTime(5, () -> { f.expect(f.execute(f.transfer(menu, 2)), "INSUFFICIENT_CAPACITY"); h.assertTrue(chest.getItem(0).getCount() == 7 && f.actor.containerMenu.getCarried().isEmpty(), "capacity rejection does not pick up source"); });
        h.runAtTickTime(10, () -> { chest.setItem(1, new ItemStack(Items.DIAMOND, 62)); f.expect(f.execute(f.transfer(menu, 1)), "STALE_STATE"); });
        var fresh = new JsonObject[1]; h.runAtTickTime(15, () -> fresh[0] = f.execute(f.request("pigmee.menu")));
        h.runAtTickTime(20, () -> { f.expect(f.execute(f.transfer(fresh[0], 8)), "INSUFFICIENT_ITEMS"); h.assertTrue(chest.getItem(0).getCount() == 7 && chest.getItem(1).getCount() == 62 && f.actor.containerMenu.getCarried().isEmpty(), "quantity and revision validation precede native clicks"); f.finish(); });
    }

    @GameTest(template = "empty", timeoutTicks = 70)
    public static void nativeUseCompletionReturnsBucket(GameTestHelper h) {
        var f = new Fixture(h, 42600); f.actor.getInventory().setItem(0, new ItemStack(Items.MILK_BUCKET));
        var started = f.execute(f.request("pigmee.use_item")); f.expect(started, "RUNNING");
        h.runAtTickTime(40, () -> { f.expect(f.task(started), "COMPLETED"); h.assertTrue(f.actor.getMainHandItem().is(Items.BUCKET) && !f.actor.isUsingItem(), "natural native use returns one bucket"); f.finish(); });
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void waitCancelAndBowReleaseUseNativeSemantics(GameTestHelper h) {
        var f = new Fixture(h, 42808); var wait = f.request("pigmee.wait"); wait.addProperty("ticks", 10); var waiting = f.execute(wait); f.expect(waiting, "ACCEPTED");
        h.runAtTickTime(12, () -> {
            f.expect(f.task(waiting), "COMPLETED"); f.actor.getInventory().setItem(0, new ItemStack(Items.BOW)); f.actor.getInventory().setItem(9, new ItemStack(Items.ARROW, 2));
        });
        var use = new JsonObject[1];
        h.runAtTickTime(15, () -> { use[0] = f.execute(f.request("pigmee.use_item")); f.expect(use[0], "RUNNING"); });
        h.runAtTickTime(22, () -> {
            var release = f.request("pigmee.use_item"); release.addProperty("mode", "release"); f.expect(f.execute(release), "COMPLETED"); f.expect(f.task(use[0]), "COMPLETED");
            h.assertTrue(f.actor.getInventory().getItem(9).getCount() == 1 && f.actor.getMainHandItem().getDamageValue() == 1, "native bow release spends one arrow and one durability");
        });
        h.runAtTickTime(27, () -> { use[0] = f.execute(f.request("pigmee.use_item")); f.expect(use[0], "RUNNING"); });
        h.runAtTickTime(34, () -> {
            var cancel = f.request("pigmee.cancel"); cancel.add("task_id", use[0].get("task_id")); f.expect(f.execute(cancel), "CANCELED");
            h.assertTrue(f.actor.getInventory().getItem(9).getCount() == 1 && !f.actor.isUsingItem(), "cancel stops use without firing another arrow"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 70)
    public static void entityUuidInteractionCannotRetargetThroughWalls(GameTestHelper h) {
        var f = new Fixture(h, 43000); var cow = EntityType.COW.create(h.getLevel()); cow.moveTo(f.target.getX() + .5, f.target.getY(), f.target.getZ() + .5); cow.setNoAi(true); cow.setNoGravity(true); h.getLevel().addFreshEntity(cow);
        f.actor.getInventory().setItem(0, new ItemStack(Items.BUCKET));
        h.runAtTickTime(3, () -> {
            var request = f.request("pigmee.interact_entity"); request.addProperty("dimension", f.actor.level().dimension().location().toString()); request.addProperty("entity_id", cow.getUUID().toString());
            var response = f.execute(request); f.expect(response, "COMPLETED"); h.assertTrue(f.actor.getMainHandItem().is(Items.MILK_BUCKET) && f.execute(request).equals(response), "native UUID milking and duplicate receipt");
        });
        h.runAtTickTime(8, () -> {
            f.actor.getInventory().setItem(0, new ItemStack(Items.BUCKET)); h.getLevel().setBlockAndUpdate(f.target.south(), Blocks.STONE.defaultBlockState()); h.getLevel().setBlockAndUpdate(f.target.south().above(), Blocks.STONE.defaultBlockState());
            var request = f.request("pigmee.interact_entity"); request.addProperty("dimension", f.actor.level().dimension().location().toString()); request.addProperty("entity_id", cow.getUUID().toString());
            f.expect(f.execute(request), "TARGET_OCCLUDED"); h.assertTrue(f.actor.getMainHandItem().is(Items.BUCKET), "wall prevents entity use"); cow.discard();
        });
        h.runAtTickTime(13, () -> { var request = f.request("pigmee.interact_entity"); request.addProperty("dimension", f.actor.level().dimension().location().toString()); request.addProperty("entity_id", cow.getUUID().toString()); f.expect(f.execute(request), "TARGET_CHANGED"); f.finish(); });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void nativeProtectionAndHookRevocationPreserveMaterials(GameTestHelper h) {
        var f = new Fixture(h, 43208); h.getLevel().setBlockAndUpdate(f.target, Blocks.STONE.defaultBlockState()); f.actor.getInventory().setItem(0, new ItemStack(Items.STONE, 7));
        BLOCK.put(f.actor.getUUID(), event -> event.setCanceled(true)); f.expect(f.execute(f.target("pigmee.place")), "BLOCKED");
        h.runAtTickTime(5, () -> {
            BLOCK.put(f.actor.getUUID(), event -> f.dispatcher.revoke(f.actor.getUUID())); f.expect(f.execute(f.target("pigmee.place")), "STALE_SESSION");
            h.assertTrue(f.actor.getMainHandItem().getCount() == 7 && h.getLevel().isEmptyBlock(f.target.south()), "revoked native callback cannot place or spend resources"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 65)
    public static void exactMenuTransferHasBoundedClicksAndOneReceipt(GameTestHelper h) {
        var f = new Fixture(h, 43400); var chest = new SimpleContainer(27); chest.setItem(0, new ItemStack(Items.DIAMOND, 7)); f.actor.containerMenu = ChestMenu.threeRows(1, f.actor.getInventory(), chest);
        var menu = f.execute(f.request("pigmee.menu")); var started = new JsonObject[1]; var previous = new int[1];
        h.runAtTickTime(5, () -> { var request = f.transfer(menu, 3); started[0] = f.execute(request); f.expect(started[0], "ACCEPTED"); h.assertTrue(f.execute(request).equals(started[0]), "transfer replay keeps one task"); });
        for (int tick = 6; tick <= 16; tick++) h.runAtTickTime(tick, () -> {
            int current = chest.getItem(1).getCount(); h.assertTrue(current - previous[0] <= 1 && current >= previous[0] && f.diamonds(chest) == 7, "one destination click per tick and one authoritative stack"); previous[0] = current;
        });
        h.runAtTickTime(20, () -> {
            var result = f.task(started[0]); f.expect(result, "COMPLETED"); h.assertTrue(result.getAsJsonObject("details").get("transferred_amount").getAsInt() == 3 && chest.getItem(0).getCount() == 4 && chest.getItem(1).getCount() == 3 && f.actor.containerMenu.getCarried().isEmpty(), "exact transfer returns source remainder and empty cursor"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 60)
    public static void transferStaleStateAndCallbackRevocationSettlePartialResults(GameTestHelper h) {
        var f = new Fixture(h, 43608); var armed = new boolean[1];
        var chest = new SimpleContainer(27) { @Override public void setChanged() { super.setChanged(); if (armed[0] && getItem(1).getCount() == 1) { armed[0] = false; f.dispatcher.revoke(f.actor.getUUID()); } } };
        chest.setItem(0, new ItemStack(Items.DIAMOND, 7)); f.actor.containerMenu = ChestMenu.threeRows(1, f.actor.getInventory(), chest);
        var menu = f.execute(f.request("pigmee.menu")); var started = new JsonObject[1];
        h.runAtTickTime(5, () -> { started[0] = f.execute(f.transfer(menu, 7)); f.expect(started[0], "ACCEPTED"); });
        h.runAtTickTime(8, () -> chest.setItem(0, new ItemStack(Items.EMERALD)));
        h.runAtTickTime(15, () -> {
            var result = f.task(started[0]); f.expect(result, "STALE_STATE"); h.assertTrue(f.diamonds(chest) == 7 && f.actor.containerMenu.getCarried().isEmpty(), "stale source aborts and settles cursor once");
            chest.setItem(0, new ItemStack(Items.DIAMOND, 7)); chest.setItem(1, ItemStack.EMPTY); for (int i = 0; i < 36; i++) f.actor.getInventory().setItem(i, ItemStack.EMPTY);
            f.actor.containerMenu = ChestMenu.threeRows(2, f.actor.getInventory(), chest);
        });
        var newer = new JsonObject[1];
        h.runAtTickTime(20, () -> newer[0] = f.execute(f.request("pigmee.menu")));
        h.runAtTickTime(25, () -> { armed[0] = true; started[0] = f.execute(f.transfer(newer[0], 7)); f.expect(started[0], "ACCEPTED"); });
        h.runAtTickTime(35, () -> {
            var result = f.task(started[0]); f.expect(result, "CANCELED"); h.assertTrue(result.getAsJsonObject("details").get("transferred_amount").getAsInt() == 1 && f.diamonds(chest) == 7 && f.actor.containerMenu.getCarried().isEmpty(), "callback revocation records one finished transfer and settles remaining six items"); f.finish();
        });
    }
}
