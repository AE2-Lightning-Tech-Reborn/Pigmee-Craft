package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_overload")
@PrefixGameTestTemplate(false)
public final class PigmeeOverloadGameTests {
    @GameTest(template = "empty", timeoutTicks = 300)
    public static void intrinsicReserveSurvivesParkingAndRecovers(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var hyper = spawn(helper, new BlockPos(55000, 100, 55000), PigmeeVariant.HYPERDIMENSIONAL);
        var normal = spawn(helper, new BlockPos(55005, 100, 55000), PigmeeVariant.NORMAL);
        var damage = level.damageSources().generic();
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(
                hyper.bodyTicks() >= 65 && normal.bodyTicks() >= 65, "native spawn protection expired")).thenExecute(() -> {
            helper.assertTrue(!hyper.hurt(damage, 20) && hyper.getHealth() == 20 && PigmeeOverloadProtection.reserve(hyper) == 12,
                    "intrinsic shield absorbs one ordinary hit and debits the exact prevented damage");
            helper.assertTrue(normal.hurt(damage, 4) && normal.getHealth() == 16, "normal actor takes native damage");
            helper.assertTrue(hyper.hurt(damage, 13) && hyper.getHealth() == 7 && PigmeeOverloadProtection.reserve(hyper) == 12,
                    "a hit the reserve cannot absorb uses native damage and leaves the intrinsic reserve unspent");
            var id = hyper.getUUID();
            manager.deactivate(id);
            var restored = manager.activate(id);
            helper.assertTrue(PigmeeOverloadProtection.reserve(restored) == 12 && restored.getHealth() == 7,
                    "parking and restoring preserve the reserve and health");
            helper.startSequence().thenWaitUntil(() -> helper.assertTrue(restored.bodyTicks() >= 65, "restored body is past spawn protection"))
                    .thenExecute(() -> {
                        helper.assertTrue(PigmeeOverloadProtection.reserve(restored) >= 15 && PigmeeOverloadProtection.reserve(restored) < 16,
                                "reserve recharges with elapsed game ticks");
                        float health = restored.getHealth();
                        helper.assertTrue(!restored.hurt(damage, 15) && restored.getHealth() == health
                                && PigmeeOverloadProtection.reserve(restored) < 1, "recovered charge pays for a subsequent hit");
                        manager.deactivate(id);
                        manager.deactivate(normal.getUUID());
                        helper.succeed();
                    });
        });
    }

    @GameTest(template = "empty", timeoutTicks = 120)
    public static void deathsAreArbitratedBeforeInventorySettlement(GameTestHelper helper) {
        var level = helper.getLevel();
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        var actor = spawn(helper, new BlockPos(55032, 100, 55000), PigmeeVariant.HYPERDIMENSIONAL);
        var damage = level.damageSources().generic();
        actor.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 7));
        for (int repeat = 0; repeat < 2; repeat++) {
            actor.setHealth(0);
            actor.die(damage);
            helper.assertTrue(actor.isAlive() && !actor.deathSettled() && manager.death(actor.getUUID()) == null,
                    "cancelled death leaves no tombstone");
            helper.assertTrue(PigmeeOverloadProtection.reserve(actor) == 16 && actor.getInventory().getItem(0).getCount() == 7,
                    "same-tick death callbacks share one reserve debit and preserve inventory");
        }
        helper.runAfterDelay(4, () -> {
            actor.hurt(level.damageSources().genericKill(), 1000);
            helper.assertTrue(actor.deathSettled(), "native bypass damage can still kill the body");
        });
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(manager.active(actor.getUUID()) == null && manager.death(actor.getUUID()) != null,
                    "genuine death records the tombstone");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 180)
    public static void strongerNativeArmorTakesPriority(GameTestHelper helper) {
        if (!PigmeeCompat.hasLightningTech()) {
            helper.succeed();
            return;
        }
        var actor = spawn(helper, new BlockPos(55064, 100, 55000), PigmeeVariant.HYPERDIMENSIONAL);
        helper.startSequence().thenWaitUntil(() -> helper.assertTrue(actor.bodyTicks() >= 65, "native spawn protection expired"))
                .thenExecute(() -> {
                    LightningTech.equipMultidimensionalShield(helper, actor);
                    var damage = helper.getLevel().damageSources().generic();
                    helper.assertTrue(!actor.hurt(damage, 10) && actor.getHealth() == 20
                            && PigmeeOverloadProtection.reserve(actor) == 32, "the stronger native shield absorbs the hit without an intrinsic debit");
                    actor.setItemSlot(EquipmentSlot.CHEST, ItemStack.EMPTY);
                    helper.assertTrue(!actor.hurt(damage, 10) && PigmeeOverloadProtection.reserve(actor) == 22,
                            "after removing the equipment only the intrinsic reserve pays");
                    PigmeeWorkstationRuntime.manager(actor.server).deactivate(actor.getUUID());
                    helper.succeed();
                });
    }

    private static final class LightningTech {
        static void equipMultidimensionalShield(GameTestHelper helper, PigmeeServerPlayer actor) {
            var armor = com.moakiee.ae2lt.registry.ModItems.CELESTWEAVE_CORE.toStack();
            var registries = actor.registryAccess();
            com.moakiee.ae2lt.celestweave.CelestweaveArmorState.setSlot(armor, registries,
                    com.moakiee.ae2lt.celestweave.CelestweaveArmorState.SLOT_CORE,
                    com.moakiee.ae2lt.registry.ModItems.ULTIMATE_OVERLOAD_CORE.toStack());
            helper.assertTrue(com.moakiee.ae2lt.celestweave.CelestweaveArmorState.installOneModule(armor, registries,
                    com.moakiee.ae2lt.registry.ModItems.ENERGY_MODULE_T3.toStack()), "native energy module installed");
            helper.assertTrue(com.moakiee.ae2lt.celestweave.CelestweaveArmorState.installOneModule(armor, registries,
                    com.moakiee.ae2lt.registry.ModItems.CELESTWEAVE_SUBMODULE_MULTIDIMENSIONAL_PROTECTION.toStack()), "native strongest shield installed");
            com.moakiee.ae2lt.celestweave.ArmorEnergyBuffer.write(armor, registries, 20_000_000_000L);
            actor.setItemSlot(EquipmentSlot.CHEST, armor);
            com.moakiee.ae2lt.celestweave.CelestweaveArmorState.syncSubmoduleActiveState(actor, armor, registries,
                    true, net.neoforged.api.distmarker.Dist.DEDICATED_SERVER);
            helper.assertTrue(com.moakiee.ae2lt.celestweave.CelestweaveArmorState.isSubmoduleRuntimeActive(
                    armor, "multidimensional_protection"), "native module is active");
        }
    }

    private static PigmeeServerPlayer spawn(GameTestHelper helper, BlockPos base, PigmeeVariant variant) {
        var level = helper.getLevel();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            level.setBlockAndUpdate(base.offset(x, -1, z), Blocks.STONE.defaultBlockState());
        }
        var manager = PigmeeWorkstationRuntime.manager(level.getServer());
        return manager.activate(manager.prepare(UUID.randomUUID(), level, Vec3.atBottomCenterOf(base), 0, variant).id);
    }
}
