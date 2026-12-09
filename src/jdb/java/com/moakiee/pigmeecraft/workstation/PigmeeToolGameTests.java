package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_tools")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeToolGameTests {
    private static int nextFixture;
    private static final Map<UUID, Consumer<PlayerInteractEvent.LeftClickBlock>> LEFT = new HashMap<>();
    private static final Map<UUID, Consumer<BlockEvent.BreakEvent>> BREAK = new HashMap<>();
    private static final Map<UUID, Consumer<PlayerInteractEvent.EntityInteract>> ENTITY = new HashMap<>();
    private static final Map<UUID, Consumer<PlayerInteractEvent.EntityInteractSpecific>> ENTITY_AT = new HashMap<>();
    @SubscribeEvent public static void left(PlayerInteractEvent.LeftClickBlock e) { var f = LEFT.get(e.getEntity().getUUID()); if (f != null) f.accept(e); }
    @SubscribeEvent public static void broken(BlockEvent.BreakEvent e) { var f = BREAK.get(e.getPlayer().getUUID()); if (f != null) f.accept(e); }
    @SubscribeEvent public static void entity(PlayerInteractEvent.EntityInteract e) { var f = ENTITY.get(e.getEntity().getUUID()); if (f != null) f.accept(e); }
    @SubscribeEvent public static void entityAt(PlayerInteractEvent.EntityInteractSpecific e) { var f = ENTITY_AT.get(e.getEntity().getUUID()); if (f != null) f.accept(e); }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void survivalMiningUsesNativeDropsAndDurability(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.heartbeat();
        f.action(PigmeeNativeActions.START_BREAK, 0);
        h.runAfterDelay(30, () -> {
            h.assertTrue(f.level.isEmptyBlock(f.target), "survival stone mined after native progress");
            h.assertTrue(f.actor.getMainHandItem().getDamageValue() == 1, "native pickaxe durability consumed once");
            int drops = f.level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(f.target).inflate(3)).stream()
                    .filter(e -> e.getItem().is(Items.COBBLESTONE)).mapToInt(e -> e.getItem().getCount()).sum();
            int pickedUp = f.actor.getInventory().items.stream().filter(i -> i.is(Items.COBBLESTONE)).mapToInt(ItemStack::getCount).sum();
            h.assertTrue(drops + pickedUp == 1, "exactly one native cobblestone across world drops and body pickup: drops=" + drops + ", inventory=" + pickedUp); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void releaseAndMissingHeartbeatAbortMining(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL);
        f.actor.getInventory().setItem(0, new ItemStack(Items.WOODEN_PICKAXE));
        f.action(PigmeeNativeActions.START_BREAK, 0);
        f.action(PigmeeNativeActions.STOP_BREAK, 1);
        h.runAfterDelay(35, () -> {
            h.assertTrue(f.level.getBlockState(f.target).is(Blocks.STONE) && f.actor.getMainHandItem().getDamageValue() == 0, "same tick release cannot complete later");
            f.input(); f.action(PigmeeNativeActions.START_BREAK, 2);
        });
        h.runAfterDelay(70, () -> {
            h.assertTrue(f.level.getBlockState(f.target).is(Blocks.STONE), "missing heartbeat prevents delayed completion"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void changedAimAndToolAbortMining(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.heartbeat();
        f.actor.getInventory().setItem(0, new ItemStack(Items.WOODEN_PICKAXE));
        f.action(PigmeeNativeActions.START_BREAK, 0);
        h.runAfterDelay(2, () -> f.yaw = 90);
        h.runAfterDelay(35, () -> {
            h.assertTrue(f.level.getBlockState(f.target).is(Blocks.STONE), "looking away cancels mining");
            f.yaw = 0; f.action(PigmeeNativeActions.START_BREAK, 1);
            f.actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        });
        h.runAfterDelay(70, () -> { h.assertTrue(f.level.getBlockState(f.target).is(Blocks.STONE), "changing tool cancels previous progress"); f.finish(); });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void protectionAndRevocationPreventBreak(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.heartbeat();
        LEFT.put(f.actor.getUUID(), e -> e.setCanceled(true));
        f.action(PigmeeNativeActions.START_BREAK, 0);
        h.runAfterDelay(20, () -> {
            h.assertTrue(f.level.getBlockState(f.target).is(Blocks.STONE), "cancelled left-click prevents break");
            LEFT.remove(f.actor.getUUID()); BREAK.put(f.actor.getUUID(), e -> e.setCanceled(true));
            f.action(PigmeeNativeActions.START_BREAK, 1);
        });
        h.runAfterDelay(45, () -> {
            h.assertTrue(f.level.getBlockState(f.target).is(Blocks.STONE) && f.actor.getMainHandItem().getDamageValue() == 0, "cancelled final break preserves tool and block");
            BREAK.put(f.actor.getUUID(), e -> f.manager.controls().release(f.owner, f.lease.token));
            f.action(PigmeeNativeActions.START_BREAK, 2);
        });
        h.runAfterDelay(70, () -> {
            h.assertTrue(!f.manager.controls().isCurrent(f.owner, f.lease.token) && f.level.getBlockState(f.target).is(Blocks.STONE)
                    && f.actor.getMainHandItem().getDamageValue() == 0, "break hook revocation prevents native removal and wear"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void creativeAndAdventureRespectNativeModes(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.CREATIVE); f.heartbeat();
        f.action(PigmeeNativeActions.START_BREAK, 0);
        h.assertTrue(f.level.isEmptyBlock(f.target) && f.actor.getMainHandItem().getDamageValue() == 0, "creative instant mine without wear");
        h.assertTrue(f.level.getEntitiesOfClass(ItemEntity.class, new net.minecraft.world.phys.AABB(f.target).inflate(3)).isEmpty(), "creative mining has no drop");
        f.level.setBlockAndUpdate(f.target, Blocks.STONE.defaultBlockState()); f.actor.setGameMode(GameType.ADVENTURE);
        h.runAfterDelay(2, () -> {
            f.action(PigmeeNativeActions.START_BREAK, 1);
            h.assertTrue(f.level.getBlockState(f.target).is(Blocks.STONE), "adventure tools cannot break without permission component");
            f.actor.setGameMode(GameType.SURVIVAL); f.level.setBlockAndUpdate(f.target, Blocks.BEDROCK.defaultBlockState());
        });
        h.runAfterDelay(4, () -> {
            f.action(PigmeeNativeActions.START_BREAK, 2);
            h.assertTrue(f.lease.actionResult.equals("blocked") && f.level.getBlockState(f.target).is(Blocks.BEDROCK), "unbreakable block refused"); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void entityMainAndOffhandUseRespectProtection(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.heartbeat();
        f.level.setBlockAndUpdate(f.target, Blocks.AIR.defaultBlockState());
        f.pitch = 15;
        var cow = EntityType.COW.create(f.level); cow.setNoAi(true); cow.setNoGravity(true);
        cow.moveTo(f.base.getX() + .5, 100, f.base.getZ() + 2.5, 0, 0); f.level.addFreshEntity(cow);
        f.actor.getInventory().setItem(0, new ItemStack(Items.BUCKET));
        ENTITY.put(f.actor.getUUID(), e -> { e.setCanceled(true); e.setCancellationResult(InteractionResult.PASS); });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
                f.actor.getBoundingBox().inflate(4)).contains(cow), "cow admitted to native entity query"))
        .thenExecute(() -> {
            f.action(PigmeeNativeActions.USE_MAIN, 0);
            h.assertTrue(f.actor.getMainHandItem().is(Items.BUCKET), "cancelled entity PASS does not milk cow");
        }).thenIdle(2).thenExecute(() -> {
            ENTITY.remove(f.actor.getUUID()); f.action(PigmeeNativeActions.USE_MAIN, 1);
            h.assertTrue(f.actor.getMainHandItem().is(Items.MILK_BUCKET), "native main hand milking returns milk");
            f.actor.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.BUCKET));
        }).thenIdle(2).thenExecute(() -> {
            f.action(PigmeeNativeActions.USE_OFF, 2);
            h.assertTrue(f.actor.getOffhandItem().is(Items.MILK_BUCKET), "native offhand milking isolated from controller");
            h.assertTrue(f.owner.getMainHandItem().getItem() instanceof PigmeeRemoteControlItem, "controller inventory independent");
            cow.discard(); f.finish();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void entityPassStartsBowAndUsesCurrentHandAfterHook(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.heartbeat(); f.pitch = 15;
        f.level.setBlockAndUpdate(f.target, Blocks.AIR.defaultBlockState());
        var cow = EntityType.COW.create(f.level); cow.setNoAi(true); cow.setNoGravity(true);
        cow.moveTo(f.base.getX() + .5, 100, f.base.getZ() + 2.5, 0, 0); f.level.addFreshEntity(cow);
        f.actor.setItemInHand(InteractionHand.MAIN_HAND, Items.BOW.getDefaultInstance());
        f.actor.getInventory().setItem(8, Items.ARROW.getDefaultInstance());
        f.actor.getFoodData().setFoodLevel(10);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
                f.actor.getBoundingBox().inflate(4)).contains(cow), "cow admitted to native entity query"))
                .thenExecute(() -> {
                    f.action(PigmeeNativeActions.USE_MAIN, 0);
                    h.assertTrue(f.actor.isUsingItem() && f.actor.getUseItem().is(Items.BOW)
                            && f.actor.getInventory().countItem(Items.ARROW) == 1,
                            "uncancelled entity PASS falls through to native bow use without spending the arrow");
                }).thenIdle(2).thenExecute(() -> {
                    f.actor.stopUsingItem();
                    ENTITY.put(f.actor.getUUID(), event -> f.actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 2)));
                    f.action(PigmeeNativeActions.USE_MAIN, 1);
                    h.assertTrue(f.actor.isUsingItem() && f.actor.getUseItem().is(Items.APPLE),
                            "fallback rereads the current hand after an entity hook replaces the item");
                }).thenIdle(40).thenExecute(() -> {
                    h.assertTrue(f.actor.getMainHandItem().is(Items.APPLE) && f.actor.getMainHandItem().getCount() == 1
                            && f.actor.getInventory().countItem(Items.ARROW) == 1
                            && f.owner.getMainHandItem().getItem() instanceof PigmeeRemoteControlItem,
                            "native food completion consumes one actor apple and leaves controller inventory and arrow independent");
                    cow.discard(); f.finish();
                });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void cancelledEntityPassAndRevocationNeverStartAirUse(GameTestHelper h) {
        var f = new Fixture(h, PigmeeVariant.NORMAL); f.heartbeat(); f.pitch = 15;
        f.level.setBlockAndUpdate(f.target, Blocks.AIR.defaultBlockState());
        var cow = EntityType.COW.create(f.level); cow.setNoAi(true); cow.setNoGravity(true);
        cow.moveTo(f.base.getX() + .5, 100, f.base.getZ() + 2.5, 0, 0); f.level.addFreshEntity(cow);
        f.actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.APPLE, 2));
        f.actor.getFoodData().setFoodLevel(10);
        ENTITY_AT.put(f.actor.getUUID(), event -> { event.setCanceled(true); event.setCancellationResult(InteractionResult.PASS); });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(f.level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
                f.actor.getBoundingBox().inflate(4)).contains(cow), "cow admitted to native entity query"))
                .thenExecute(() -> {
                    f.action(PigmeeNativeActions.USE_MAIN, 0);
                    h.assertTrue(!f.actor.isUsingItem() && f.actor.getMainHandItem().getCount() == 2,
                            "cancelled entity-at PASS does not begin eating");
                }).thenIdle(2).thenExecute(() -> {
                    ENTITY_AT.remove(f.actor.getUUID());
                    ENTITY.put(f.actor.getUUID(), event -> { event.setCanceled(true); event.setCancellationResult(InteractionResult.PASS); });
                    f.action(PigmeeNativeActions.USE_MAIN, 1);
                    h.assertTrue(!f.actor.isUsingItem() && f.actor.getMainHandItem().getCount() == 2,
                            "cancelled general entity PASS does not begin eating");
                }).thenIdle(2).thenExecute(() -> {
                    ENTITY.put(f.actor.getUUID(), event -> f.manager.controls().release(f.owner, f.lease.token));
                    f.action(PigmeeNativeActions.USE_MAIN, 2);
                    h.assertTrue(!f.manager.controls().isCurrent(f.owner, f.lease.token) && !f.actor.isUsingItem()
                            && f.actor.getMainHandItem().getCount() == 2, "entity-hook revocation prevents item fallback");
                    cow.discard(); f.finish();
                });
    }

    private static final class Fixture {
        final GameTestHelper h; final ServerLevel level; final PigmeeActorManager manager;
        final ServerPlayer owner; final PigmeeServerPlayer actor; final PigmeeControlLeases.Lease lease;
        final BlockPos base, target;
        int inputSequence; float yaw, pitch; boolean finished;
        Fixture(GameTestHelper h, PigmeeVariant variant) {
            this.h = h; level = h.getLevel(); manager = PigmeeWorkstationRuntime.manager(level.getServer());
            base = new BlockPos(27000 + 32 * nextFixture++, 100, 27000); target = base.south(2).above();
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 4; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            level.setBlockAndUpdate(target, Blocks.STONE.defaultBlockState());
            owner = new Principal(level); owner.moveTo(base.getX() + .5, 100, base.getZ() - 2.5, 0, 0);
            actor = manager.activate(manager.prepare(owner.getUUID(), level, new Vec3(base.getX() + .5, 100, base.getZ() + .5), 0, variant).id);
            actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
            owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor); lease = manager.controls().acquire(owner, actor.getUUID()); input();
        }
        void input() { manager.controls().input(owner, lease.token, inputSequence++, 0, yaw, pitch); }
        void heartbeat() { h.onEachTick(() -> { if (!finished) input(); }); }
        void action(int kind, int seq) { h.assertTrue(manager.controls().action(owner, lease.token, seq, kind, 0, yaw, pitch), "valid tool action dispatched"); }
        void finish() { finished = true; LEFT.remove(actor.getUUID()); BREAK.remove(actor.getUUID()); ENTITY.remove(actor.getUUID()); ENTITY_AT.remove(actor.getUUID()); manager.deactivate(actor.getUUID()); h.succeed(); }
    }
    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) { super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "ToolsQA"), ClientInformation.createDefault()); }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}
