package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.integration.create.*;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class RunningWheelLureGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 2);
    private static final String CYCLE = "pigmeecraft:running_wheel_lure";

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void lureCostsOneDurabilityAndCannotRefreshOrBeOverwritten(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(wheel, player);
        var rod = new ItemStack(Items.CARROT_ON_A_STICK);
        use(wheel, player, rod);
        h.assertTrue(rod.is(Items.CARROT_ON_A_STICK) && rod.getCount() == 1 && rod.getDamageValue() == 1,
                "A successful lure must retain the rod and charge one vanilla durability");
        h.assertTrue(wheel.boost() == WheelBoost.LURED && wheel.remainingBoostTicks() == 36000,
                "Lure must work for 30 minutes");
        h.assertTrue(wheel.getGeneratedSpeed() == 128 && wheel.calculateAddedStressCapacity() == 32,
                "Lure must grant the golden-carrot output");
        var cycle = cycle(wheel.pigmeeStack());
        h.assertTrue(cycle.getLong("StrikeEndsAt") - cycle.getLong("WorkEndsAt") == 12000,
                "The scheduled strike must last ten minutes");
        h.runAfterDelay(5, () -> {
            long remaining = wheel.remainingBoostTicks();
            use(wheel, player, rod);
            h.assertTrue(rod.getDamageValue() == 1 && wheel.remainingBoostTicks() == remaining,
                    "Repeated use must neither damage the rod nor postpone the strike");
            for (var item : new net.minecraft.world.item.Item[]{Items.CARROT, PigmeeItems.HONEY_GLAZED_CARROT.get(), Items.GOLDEN_CARROT}) {
                var meal = new ItemStack(item, 3); use(wheel, player, meal);
                h.assertTrue(meal.getCount() == 3 && wheel.remainingBoostTicks() == remaining,
                        "Food cannot overwrite or refresh a pending lure cycle");
            }
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 100)
    public static void strikeConsumesActualNetworkCapacityAndCanOverloadIt(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(wheel, player);
        use(wheel, player, new ItemStack(Items.CARROT_ON_A_STICK));
        var otherPos = POS.east(2);
        h.setBlock(otherPos, CreateIntegration.RUNNING_WHEEL.get());
        var other = (RunningWheelBlockEntity) h.getBlockEntity(otherPos);
        insert(other, player); use(other, player, new ItemStack(Items.GOLDEN_CARROT));
        h.runAfterDelay(5, () -> {
            h.assertTrue(wheel.getOrCreateNetwork().calculateCapacity() == 8192, "Two generators must start at 8192 SU");
            long now = h.getLevel().getGameTime();
            setCycleTimes(wheel, now + 2, now + 12002);
            h.runAfterDelay(6, () -> {
                h.assertTrue(wheel.isStriking() && wheel.getGeneratedSpeed() == 0 && wheel.calculateAddedStressCapacity() == 0,
                        "Strike must remove all generated capacity");
                h.assertTrue(wheel.getSpeed() == 128 && wheel.calculateStressApplied() == 32,
                        "An external generator may drive the striking wheel, which becomes a 32 SU/RPM consumer");
                h.assertTrue(wheel.getOrCreateNetwork().calculateCapacity() == 4096
                        && wheel.getOrCreateNetwork().calculateStress() == 4096,
                        "The actual Create network must lose 4096 SU of supply and gain 4096 SU of load");
                h.setBlock(POS.west(), AllBlocks.MECHANICAL_PRESS.getDefaultState().setValue(
                        com.simibubi.create.content.kinetics.base.HorizontalKineticBlock.HORIZONTAL_FACING, Direction.EAST));
                h.runAfterDelay(5, () -> {
                    h.assertTrue(other.isOverStressed() && other.getSpeed() == 0, "Adding a press must overload the remaining source");
                    var carrot = new ItemStack(Items.CARROT);
                    use(wheel, player, carrot);
                    h.assertTrue(carrot.isEmpty(), "Ending the strike must consume one carrot");
                    h.runAfterDelay(5, () -> {
                        h.assertTrue(!wheel.isStriking() && wheel.calculateStressApplied() == 0
                                && !other.isOverStressed() && other.getSpeed() == 128,
                                "The carrot must remove the strike load and restore the real network");
                        h.succeed();
                    });
                });
            });
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void loneWheelStopsDuringStrikeThenRestartsAtBaseSpeed(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(wheel, player);
        use(wheel, player, new ItemStack(Items.CARROT_ON_A_STICK));
        long now = h.getLevel().getGameTime();
        setCycleTimes(wheel, now + 4, now + 12);
        h.runAfterDelay(2, () -> h.assertTrue(wheel.boost() == WheelBoost.LURED, "No early strike"));
        h.runAfterDelay(8, () -> {
            h.assertTrue(wheel.isStriking() && wheel.getSpeed() == 0, "A lone striking wheel must stop");
            for (var item : new net.minecraft.world.item.Item[]{Items.GOLDEN_CARROT, Items.CARROT_ON_A_STICK}) {
                var stack = new ItemStack(item); use(wheel, player, stack);
                h.assertTrue(stack.getCount() == 1 && stack.getDamageValue() == 0 && wheel.isStriking(),
                        "Golden carrots and rods cannot end a strike and must cost nothing");
            }
        });
        h.runAfterDelay(17, () -> {
            h.assertTrue(wheel.boost() == WheelBoost.NONE && wheel.getSpeed() == 32
                    && ((KineticBlockEntity) h.getBlockEntity(POS.east())).getSpeed() == 32,
                    "Strike expiry must restore base generation and the connected shaft");
            h.assertTrue(!wheel.pigmeeStack().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CYCLE),
                    "Finished cycle data must be removed");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void carrotEndsStrikeWithoutBoostAndPersistsRecovery(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(wheel, player);
        use(wheel, player, new ItemStack(Items.CARROT_ON_A_STICK));
        long now = h.getLevel().getGameTime();
        setCycleTimes(wheel, now + 4, now + 12004);
        h.runAfterDelay(8, () -> {
            h.assertTrue(wheel.isStriking() && wheel.getSpeed() == 0, "Worker must enter its scheduled strike");
            var carrots = new ItemStack(Items.CARROT, 2);
            use(wheel, player, carrots);
            h.assertTrue(carrots.getCount() == 1 && wheel.boost() == WheelBoost.NONE
                    && wheel.remainingBoostTicks() == 0 && wheel.getGeneratedSpeed() == 32
                    && wheel.calculateStressApplied() == 0,
                    "One carrot must restore base generation without a carrot boost or timer");
            h.assertTrue(!wheel.pigmeeStack().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CYCLE),
                    "Recovery must clear the persisted strike cycle");
            h.runAfterDelay(5, () -> {
                h.assertTrue(wheel.getSpeed() == 32
                        && ((KineticBlockEntity) h.getBlockEntity(POS.east())).getSpeed() == 32,
                        "Carrot recovery must drive the real shaft at base speed");
                var registries = h.getLevel().registryAccess();
                var restored = new RunningWheelBlockEntity(wheel.getBlockPos(), wheel.getBlockState());
                restored.setLevel(h.getLevel());
                restored.loadWithComponents(wheel.saveWithoutMetadata(registries), registries);
                h.assertTrue(restored.boost() == WheelBoost.NONE && restored.remainingBoostTicks() == 0
                        && restored.getGeneratedSpeed() == 32,
                        "A fresh entity loaded from the recovered save must have no boost or pending strike");
                var recovered = wheel.removePigmee();
                h.runAfterDelay(2, () -> {
                    use(wheel, player, recovered);
                    h.runAfterDelay(5, () -> {
                        h.assertTrue(wheel.boost() == WheelBoost.NONE && wheel.remainingBoostTicks() == 0
                                && wheel.getSpeed() == 32
                                && ((KineticBlockEntity) h.getBlockEntity(POS.east())).getSpeed() == 32,
                                "Reinserting a recovered Pigmee must keep the shaft at base speed");
                        h.succeed();
                    });
                });
            });
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void honeyGlazedCarrotEndsStrikeWithBoost(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(wheel, player);
        use(wheel, player, new ItemStack(Items.CARROT_ON_A_STICK));
        long now = h.getLevel().getGameTime();
        setCycleTimes(wheel, now + 4, now + 12004);
        h.runAfterDelay(8, () -> {
            h.assertTrue(wheel.isStriking() && wheel.getSpeed() == 0, "Worker must enter its scheduled strike");
            var glazed = new ItemStack(PigmeeItems.HONEY_GLAZED_CARROT.get(), 2);
            use(wheel, player, glazed);
            h.assertTrue(glazed.getCount() == 1 && wheel.boost() == WheelBoost.HONEY_GLAZED_CARROT
                    && wheel.remainingBoostTicks() == 12000 && wheel.getGeneratedSpeed() == 96
                    && wheel.calculateAddedStressCapacity() == 16 && wheel.calculateStressApplied() == 0,
                    "Honey-glazed carrot must clear strike and immediately grant its 96 RPM boost");
            h.assertTrue(!wheel.pigmeeStack().getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).contains(CYCLE),
                    "Recovery must clear the persisted strike cycle");
            h.runAfterDelay(5, () -> {
                h.assertTrue(wheel.getSpeed() == 96
                        && ((KineticBlockEntity) h.getBlockEntity(POS.east())).getSpeed() == 96,
                        "Honey-glazed carrot recovery must drive the connected shaft at 96 RPM");
                h.succeed();
            });
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void unloadedDeadlinesResumeTheRemainingStrikeWithoutExtendingIt(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(wheel, player);
        use(wheel, player, new ItemStack(Items.CARROT_ON_A_STICK));
        var snapshot = wheel.saveWithoutMetadata(h.getLevel().registryAccess());
        var restored = new RunningWheelBlockEntity(wheel.getBlockPos(), wheel.getBlockState());
        restored.setLevel(h.getLevel()); restored.loadWithComponents(snapshot, h.getLevel().registryAccess());
        h.assertTrue(restored.remainingBoostTicks() == 36000 && cycle(restored.pigmeeStack()).equals(cycle(wheel.pigmeeStack())),
                "Saving/reloading must preserve both absolute deadlines");
        long now = h.getLevel().getGameTime();
        setCycleTimes(wheel, now - 1, now + 60);
        h.assertTrue(wheel.isStriking() && wheel.remainingBoostTicks() == 60, "Reload after work must only restore remaining strike time");
        setCycleTimes(wheel, now - 2, now - 1);
        h.assertTrue(wheel.boost() == WheelBoost.NONE && wheel.remainingBoostTicks() == 0,
                "Reload after both deadlines must not start a fresh strike");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void retrievalPlacementAndDollDropsPreserveThePendingCycle(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h);
        var pigmee = new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get());
        pigmee.set(DataComponents.CUSTOM_NAME, Component.literal("Patient Runner"));
        CustomData.update(DataComponents.CUSTOM_DATA, pigmee, data -> data.putString("Unrelated", "keep"));
        use(wheel, player, pigmee); use(wheel, player, new ItemStack(Items.CARROT_ON_A_STICK));
        var expected = cycle(wheel.pigmeeStack());
        var returned = wheel.removePigmee();
        h.assertTrue(cycle(returned).equals(expected), "Retrieval must keep the schedule on the Pigmee");
        var support = new BlockPos(1, 1, 1); h.setBlock(support, Blocks.STONE);
        player.setItemInHand(InteractionHand.MAIN_HAND, returned);
        returned.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(h.absolutePos(support)).add(0, .5, 0), Direction.UP, h.absolutePos(support), false)));
        var doll = h.getBlockEntity(support.above());
        h.assertTrue(doll != null, "Real BlockItem placement must create the doll");
        doll.loadWithComponents(doll.saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.getLevel().destroyBlock(h.absolutePos(support.above()), true);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(support.above())).inflate(.8));
        var item = drops.stream().filter(e -> e.getItem().is(PigmeeFumos.PIGMEE_FUMO_ITEM.get())).findFirst().orElseThrow();
        var dropped = item.getItem().copy(); item.discard();
        h.assertTrue(cycle(dropped).equals(expected)
                && dropped.get(DataComponents.CUSTOM_NAME).getString().equals("Patient Runner")
                && dropped.get(DataComponents.CUSTOM_DATA).copyTag().getString("Unrelated").equals("keep"),
                "Doll placement, save and loot must preserve the cycle, name and unrelated data");
        use(wheel, player, dropped);
        h.assertTrue(wheel.boost() == WheelBoost.LURED && cycle(wheel.pigmeeStack()).equals(expected),
                "Re-insertion must retain the original strike deadline");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void breakingTheWheelKeepsTheStrikeOnItsPigmeeDrop(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(wheel, player);
        use(wheel, player, new ItemStack(Items.CARROT_ON_A_STICK));
        long now = h.getLevel().getGameTime(); setCycleTimes(wheel, now - 1, now + 100);
        var expected = cycle(wheel.pigmeeStack());
        h.getLevel().destroyBlock(wheel.getBlockPos(), true);
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POS)).inflate(1));
        var pigmee = drops.stream().filter(e -> e.getItem().is(PigmeeFumos.PIGMEE_FUMO_ITEM.get())).findFirst().orElseThrow().getItem().copy();
        h.assertTrue(cycle(pigmee).equals(expected), "Breaking the wheel must preserve an active strike");
        h.setBlock(POS, CreateIntegration.RUNNING_WHEEL.get());
        var replacement = (RunningWheelBlockEntity) h.getBlockEntity(POS); use(replacement, player, pigmee);
        h.assertTrue(replacement.isStriking() && replacement.remainingBoostTicks() == 100,
                "A replacement wheel must resume the same strike");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void unbreakingIsAppliedByActualRepeatedRodInteractions(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h);
        var rod = new ItemStack(Items.CARROT_ON_A_STICK);
        rod.set(DataComponents.MAX_DAMAGE, 128);
        var unbreaking = h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING);
        rod.enchant(unbreaking, 3);
        for (int i = 0; i < 64; i++) {
            wheel.removePigmee(); insert(wheel, player); use(wheel, player, rod);
            h.assertTrue(wheel.boost() == WheelBoost.LURED, "Each fresh worker must receive a real lure interaction");
        }
        // Unbreaking III independently saves each point with 75% probability. Charging all 64 points
        // would be evidence of bypassing vanilla damage (the vanilla probability is 4^-64).
        h.assertTrue(rod.getCount() == 1 && rod.getDamageValue() < 64,
                "Unbreaking III must prevent some durability loss, got " + rod.getDamageValue());
        h.assertTrue(rod.getEnchantments().getLevel(unbreaking) == 3, "Durability processing must preserve the enchantment");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void emptyWheelCreativeAndBothHandsUseDurabilityRules(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h);
        var unused = new ItemStack(Items.CARROT_ON_A_STICK); use(wheel, player, unused);
        h.assertTrue(unused.getDamageValue() == 0, "No worker means no durability charge");
        for (var hand : InteractionHand.values()) {
            wheel.removePigmee(); insert(wheel, player);
            var lastUse = new ItemStack(Items.CARROT_ON_A_STICK);
            lastUse.setDamageValue(lastUse.getMaxDamage() - 1);
            player.setItemInHand(hand, lastUse);
            wheel.interact(player, hand);
            h.assertTrue(player.getItemInHand(hand).isEmpty() && lastUse.isEmpty(),
                    "An exhausted carrot stick must disappear in " + hand);
            h.assertTrue(player.getInventory().countItem(Items.FISHING_ROD) == 0,
                    "Breaking the carrot stick must not return a fishing rod");
            h.assertTrue(wheel.boost() == WheelBoost.LURED, "The final durability must still grant the lure");
        }
        wheel.removePigmee(); player.setGameMode(GameType.CREATIVE); insert(wheel, player);
        var creativeRod = new ItemStack(Items.CARROT_ON_A_STICK); use(wheel, player, creativeRod);
        h.assertTrue(creativeRod.getDamageValue() == 0 && wheel.boost() == WheelBoost.LURED, "Creative mode must not damage the rod");
        h.succeed();
    }

    public static void setCycleTimes(RunningWheelBlockEntity wheel, long workEndsAt, long strikeEndsAt) {
        var registries = wheel.getLevel().registryAccess();
        var tag = wheel.saveWithoutMetadata(registries);
        var pigmee = ItemStack.parseOptional(registries, tag.getCompound("Pigmee"));
        CustomData.update(DataComponents.CUSTOM_DATA, pigmee, data -> {
            var cycle = new CompoundTag(); cycle.putLong("WorkEndsAt", workEndsAt); cycle.putLong("StrikeEndsAt", strikeEndsAt);
            data.put(CYCLE, cycle);
        });
        tag.put("Pigmee", pigmee.saveOptional(registries));
        wheel.loadWithComponents(tag, registries); wheel.initialize();
    }
    private static CompoundTag cycle(ItemStack pigmee) { return pigmee.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(CYCLE); }
    private static RunningWheelBlockEntity wheel(GameTestHelper h) {
        h.setBlock(POS, CreateIntegration.RUNNING_WHEEL.get());
        h.setBlock(POS.east(), AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X));
        return (RunningWheelBlockEntity) h.getBlockEntity(POS);
    }
    private static FakePlayer player(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "LureTest"));
        player.setGameMode(GameType.SURVIVAL); player.setPos(Vec3.atCenterOf(h.absolutePos(POS))); return player;
    }
    private static void insert(RunningWheelBlockEntity wheel, FakePlayer player) { use(wheel, player, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get())); }
    private static void use(RunningWheelBlockEntity wheel, FakePlayer player, ItemStack stack) {
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        var hit = new BlockHitResult(Vec3.atCenterOf(wheel.getBlockPos()), Direction.NORTH, wheel.getBlockPos(), false);
        wheel.getBlockState().useItemOn(stack, wheel.getLevel(), player, InteractionHand.MAIN_HAND, hit);
    }
}
