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
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_compat")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeCompatibilityGameTests {
    private static int nextFixture;
    private static final Map<UUID, Consumer<PlayerInteractEvent.RightClickBlock>> USE_HOOKS = new HashMap<>();
    @SubscribeEvent public static void useHook(PlayerInteractEvent.RightClickBlock event) {
        var hook = USE_HOOKS.get(event.getEntity().getUUID());
        if (hook != null) hook.accept(event);
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void cancelledPassDoesNotStartEating(GameTestHelper h) {
        var f = new Fixture(h);
        f.actor.getInventory().setItem(0, new ItemStack(Items.APPLE, 5));
        f.actor.getFoodData().setFoodLevel(10);
        USE_HOOKS.put(f.actor.getUUID(), event -> { event.setCanceled(true); event.setCancellationResult(InteractionResult.PASS); });
        f.use();
        h.assertTrue(!f.actor.isUsingItem() && f.actor.getMainHandItem().getCount() == 5, "cancelled PASS never falls back to eating");
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void deniedItemUseDoesNotStartEating(GameTestHelper h) {
        var f = new Fixture(h);
        f.actor.getInventory().setItem(0, new ItemStack(Items.APPLE, 5));
        f.actor.getFoodData().setFoodLevel(10);
        USE_HOOKS.put(f.actor.getUUID(), event -> event.setUseItem(TriState.FALSE));
        f.use();
        h.assertTrue(!f.actor.isUsingItem(), "native useItem FALSE also forbids item fallback");
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void revokedLeaseCannotPlaceInSameHook(GameTestHelper h) {
        var f = new Fixture(h);
        USE_HOOKS.put(f.actor.getUUID(), event -> f.manager.controls().release(f.owner, f.lease.token));
        f.use();
        h.assertTrue(f.manager.controls().count() == 0 && f.level.isEmptyBlock(f.target.north())
                && f.actor.getMainHandItem().getCount() == 3, "revocation before native placement preserves block and items");
        f.finish();
    }

    @GameTest(template = "empty", timeoutTicks = 80)
    public static void stopInsideHookSnapshotsAfterAction(GameTestHelper h) {
        var f = new Fixture(h);
        USE_HOOKS.put(f.actor.getUUID(), event -> f.manager.deactivate(f.actor.getUUID()));
        f.use();
        h.assertTrue(f.level.isEmptyBlock(f.target.north()) && f.actor.getMainHandItem().getCount() == 3, "stop request prevents placement after callback");
        h.runAfterDelay(2, () -> {
            h.assertTrue(f.manager.active(f.actor.getUUID()) == null && f.manager.controls().count() == 0, "deferred stop completed and released lease");
            var restored = f.manager.activate(f.actor.getUUID());
            h.assertTrue(restored.getMainHandItem().getCount() == 3 && !restored.isUsingItem(), "snapshot restores exactly the post-action inventory");
            f.finish();
        });
    }

    private static final class Fixture {
        final GameTestHelper h;
        final ServerLevel level;
        final PigmeeActorManager manager;
        final ServerPlayer owner;
        final PigmeeServerPlayer actor;
        final PigmeeControlLeases.Lease lease;
        final BlockPos base, target;
        Fixture(GameTestHelper h) {
            this.h = h; level = h.getLevel(); manager = PigmeeWorkstationRuntime.manager(level.getServer());
            base = new BlockPos(25000 + 32 * nextFixture++, 100, 25000); target = base.south(2).above();
            for (int x = -3; x <= 3; x++) for (int z = -3; z <= 4; z++) {
                level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 4; y++) level.setBlockAndUpdate(base.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            level.setBlockAndUpdate(target, Blocks.STONE.defaultBlockState());
            owner = new Principal(level); owner.moveTo(base.getX() + .5, 100, base.getZ() - 2.5, 0, 0);
            actor = manager.create(owner.getUUID(), level, new Vec3(base.getX() + .5, 100, base.getZ() + .5), 0);
            actor.getInventory().setItem(0, new ItemStack(Items.STONE, 3));
            owner.getInventory().setItem(0, new ItemStack(PigmeeItems.PIGMEE_REMOTE_CONTROL.get()));
            PigmeeRemoteControlItem.bind(owner, owner.getMainHandItem(), actor);
            lease = manager.controls().acquire(owner, actor.getUUID());
            manager.controls().input(owner, lease.token, 0, 0, 0, 0);
        }
        void use() { h.assertTrue(manager.controls().action(owner, lease.token, 0, PigmeeNativeActions.USE_MAIN, 0, 0, 0), "action dispatched"); }
        void finish() { USE_HOOKS.remove(actor.getUUID()); manager.deactivate(actor.getUUID()); h.succeed(); }
    }
    private static final class Principal extends ServerPlayer {
        Principal(ServerLevel level) { super(level.getServer(), level, new GameProfile(UUID.randomUUID(), "CompatQA"), ClientInformation.createDefault()); }
        @Override public BlockPos adjustSpawnLocation(ServerLevel level, BlockPos pos) { return pos; }
    }
}


