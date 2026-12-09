package com.moakiee.pigmeecraft.workstation;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_ticks")
@PrefixGameTestTemplate(false)
@EventBusSubscriber(modid = "pigmeecraft")
public final class PigmeeTickGameTests {
    private static final Map<UUID, Runnable> FINISH = new HashMap<>(), POST = new HashMap<>();
    private static int nextFixture;
    @SubscribeEvent public static void finish(LivingEntityUseItemEvent.Finish event) {
        var hook = FINISH.remove(event.getEntity().getUUID());
        if (hook != null) hook.run();
    }
    @SubscribeEvent public static void post(PlayerTickEvent.Post event) {
        var hook = POST.remove(event.getEntity().getUUID());
        if (hook != null) hook.run();
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void finishUseStopCapturesNativeBucketResult(GameTestHelper h) {
        var f = new Fixture(h); boolean[] fired = {false};
        f.actor.setItemInHand(InteractionHand.MAIN_HAND, Items.MILK_BUCKET.getDefaultInstance());
        FINISH.put(f.actor.getUUID(), () -> {
            fired[0] = true; f.manager.deactivate(f.actor.getUUID());
            System.out.println("PIGMEE_TICK_FINISH_CALLBACK active=" + (f.manager.active(f.actor.getUUID()) == f.actor));
        });
        f.actor.startUsingItem(InteractionHand.MAIN_HAND);
        h.startSequence().thenWaitUntil(() -> h.assertTrue(fired[0] && f.manager.active(f.actor.getUUID()) == null,
                "native milk completion and requested stop have settled"))
                .thenExecute(() -> {
                    var restored = f.manager.activate(f.actor.getUUID());
                    h.assertTrue(restored.getMainHandItem().is(Items.BUCKET) && restored.getMainHandItem().getCount() == 1
                            && !restored.isUsingItem(), "native completion bucket survives stop and same-UUID restore");
                    f.close(); h.succeed();
                });
    }

    @GameTest(template = "empty", timeoutTicks = 160)
    public static void postTickStopCapturesRemainingCallbackInventoryChanges(GameTestHelper h) {
        var f = new Fixture(h); boolean[] fired = {false};
        f.actor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 7));
        POST.put(f.actor.getUUID(), () -> {
            fired[0] = true; f.manager.deactivate(f.actor.getUUID()); f.actor.getMainHandItem().grow(4);
            System.out.println("PIGMEE_TICK_POST_CALLBACK active=" + (f.manager.active(f.actor.getUUID()) == f.actor)
                    + " saved=" + f.manager.store.records.get(f.actor.getUUID()).playerData.getList("Inventory", 10).getCompound(0).getInt("count")
                    + " current=" + f.actor.getMainHandItem().getCount());
        });
        h.startSequence().thenWaitUntil(() -> h.assertTrue(fired[0] && f.manager.active(f.actor.getUUID()) == null,
                "post-tick stop has settled"))
                .thenExecute(() -> {
                    var restored = f.manager.activate(f.actor.getUUID());
                    h.assertTrue(restored.getMainHandItem().is(Items.DIAMOND) && restored.getMainHandItem().getCount() == 11,
                            "post-tick callback changes are captured after the callback returns");
                    f.close(); h.succeed();
                });
    }

    private static final class Fixture {
        final PigmeeActorManager manager; final PigmeeServerPlayer actor;
        Fixture(GameTestHelper h) {
            var level = h.getLevel(); manager = PigmeeWorkstationRuntime.manager(level.getServer());
            var pos = new BlockPos(94000 + 32 * nextFixture++, 100, 94000);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                level.setBlockAndUpdate(pos.offset(x, -1, z), Blocks.STONE.defaultBlockState());
                for (int y = 0; y < 3; y++) level.setBlockAndUpdate(pos.offset(x, y, z), Blocks.AIR.defaultBlockState());
            }
            actor = manager.create(UUID.randomUUID(), level, Vec3.atBottomCenterOf(pos), 0);
        }
        void close() {
            FINISH.remove(actor.getUUID()); POST.remove(actor.getUUID()); manager.deactivate(actor.getUUID());
        }
    }
}
