package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.create.*;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllItems;
import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class RunningWheelGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 2);
    private static final BlockPos SHAFT = POS.east();

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 100)
    public static void baseOutputDrivesAnActualCreateShaft(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(h, wheel, player);
        h.runAfterDelay(5, () -> {
            assertOutput(h, wheel, 1, handCrankCapacity());
            h.assertTrue(shaft(h).getSpeed() == wheel.getGeneratedSpeed(), "Create shaft must be driven by the wheel");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void carrotsChangeSpeedAndCapacityInTheKineticNetwork(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(h, wheel, player);
        feed(h, wheel, player, Items.CARROT);
        h.assertTrue(wheel.remainingBoostTicks() == 6000, "Carrot must last exactly five minutes");
        assertOutput(h, wheel, 2, handCrankCapacity());
        h.runAfterDelay(5, () -> {
            h.assertTrue(shaft(h).getSpeed() == 64, "Carrot must drive the shaft at 64 RPM");
            feed(h, wheel, player, PigmeeItems.HONEY_GLAZED_CARROT.get());
            h.assertTrue(wheel.remainingBoostTicks() == 12000, "Honey-glazed carrot must last exactly ten minutes");
            assertOutput(h, wheel, 3, 16);
            h.runAfterDelay(5, () -> {
                h.assertTrue(shaft(h).getSpeed() == 96, "Honey-glazed carrot must drive the shaft at 96 RPM");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 3));
                interact(wheel, player);
                h.assertTrue(player.getMainHandItem().getCount() == 3 && wheel.boost() == WheelBoost.HONEY_GLAZED_CARROT,
                        "Regular carrot must not downgrade honey-glazed carrot");
                feed(h, wheel, player, Items.GOLDEN_CARROT);
                h.assertTrue(wheel.remainingBoostTicks() == 12000, "Golden carrot must last exactly ten minutes");
                assertOutput(h, wheel, 4, 32);
                h.runAfterDelay(5, () -> {
                    h.assertTrue(shaft(h).getSpeed() == 128, "Golden carrot must drive the shaft at 128 RPM");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void goldenCarrotSupportsThirtyTwoStressPerRpm(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h);
        var press = AllBlocks.MECHANICAL_PRESS.getDefaultState()
                .setValue(com.simibubi.create.content.kinetics.base.HorizontalKineticBlock.HORIZONTAL_FACING, Direction.EAST);
        h.setBlock(SHAFT, press);
        h.setBlock(SHAFT.east(), press);
        h.setBlock(POS.west(), press);
        h.setBlock(POS.west(2), press);
        insert(h, wheel, player);
        h.runAfterDelay(5, () -> {
            h.assertTrue(wheel.isOverStressed() && wheel.getSpeed() == 0, "Four presses must overload one crank's capacity");
            feed(h, wheel, player, Items.CARROT);
            h.runAfterDelay(5, () -> {
                h.assertTrue(wheel.isOverStressed() && wheel.getSpeed() == 0,
                        "Carrot doubles speed, not the supported stress per RPM");
                feed(h, wheel, player, Items.GOLDEN_CARROT);
                h.runAfterDelay(5, () -> {
                    h.assertTrue(!wheel.isOverStressed() && wheel.getSpeed() == 128 && shaft(h).getSpeed() == 128,
                            "Golden carrot's 32 SU/RPM must power all four actual Create presses");
                    h.succeed();
                });
            });
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void refillRefreshesButDoesNotStackOrDowngrade(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(h, wheel, player);
        feed(h, wheel, player, Items.GOLDEN_CARROT);
        h.runAfterDelay(5, () -> {
            long remaining = wheel.remainingBoostTicks();
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 3));
            interact(wheel, player);
            h.assertTrue(player.getMainHandItem().getCount() == 3 && wheel.remainingBoostTicks() == remaining,
                    "Weaker food must neither consume nor extend the active golden boost");
            feed(h, wheel, player, Items.GOLDEN_CARROT);
            h.assertTrue(wheel.remainingBoostTicks() == 12000, "Same food refreshes its duration");
            assertOutput(h, wheel, 4, 32);
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void boostExpiresAtTheSavedDeadlineAndNetworkReturnsToBase(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(h, wheel, player);
        feed(h, wheel, player, Items.GOLDEN_CARROT);
        var saved = wheel.saveWithoutMetadata(h.getLevel().registryAccess());
        saved.putLong("BoostEndsAt", h.getLevel().getGameTime() + 4);
        wheel.loadWithComponents(saved, h.getLevel().registryAccess());
        h.runAfterDelay(2, () -> h.assertTrue(wheel.boost() == WheelBoost.GOLDEN_CARROT, "Must not expire early"));
        h.runAfterDelay(8, () -> {
            h.assertTrue(wheel.boost() == WheelBoost.NONE && wheel.remainingBoostTicks() == 0, "Must expire on the server");
            assertOutput(h, wheel, 1, handCrankCapacity());
            h.assertTrue(shaft(h).getSpeed() == 32, "Connected shaft must slow down after expiry");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void saveLoadPreservesItemComponentsAndDoesNotRestartTheTimer(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h);
        var named = new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), 2);
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Runner"));
        player.setItemInHand(InteractionHand.MAIN_HAND, named);
        interact(wheel, player); feed(h, wheel, player, Items.CARROT);
        var tag = wheel.saveWithoutMetadata(h.getLevel().registryAccess());
        var restored = new RunningWheelBlockEntity(wheel.getBlockPos(), wheel.getBlockState());
        restored.setLevel(h.getLevel());
        restored.loadWithComponents(tag, h.getLevel().registryAccess());
        h.assertTrue(ItemStack.isSameItemSameComponents(wheel.pigmeeStack(), restored.pigmeeStack())
                && restored.pigmeeStack().getCount() == 1, "Persist exact one Pigmee and its components");
        h.assertTrue(restored.remainingBoostTicks() == wheel.remainingBoostTicks(), "Reload must not extend the boost");
        // Emulate loading a chunk after the saved absolute game-time deadline has passed.
        tag.putLong("BoostEndsAt", h.getLevel().getGameTime() - 1);
        wheel.loadWithComponents(tag, h.getLevel().registryAccess());
        wheel.initialize();
        h.assertTrue(wheel.boost() == WheelBoost.NONE, "An expired unloaded wheel must resume at base output");
        assertOutput(h, wheel, 1, handCrankCapacity());
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void insertingAndRemovingUsesOneItemAndStopsGeneration(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(h, wheel, player);
        interact(wheel, player);
        h.assertTrue(player.getMainHandItem().getCount() == 2, "Occupied wheel must reject a second Pigmee");
        feed(h, wheel, player, Items.CARROT);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); player.setShiftKeyDown(true);
        interact(wheel, player);
        h.assertTrue(!wheel.hasPigmee() && wheel.boost() == WheelBoost.NONE && wheel.getGeneratedSpeed() == 0,
                "Removing the Pigmee must clear generation and its boost");
        h.assertTrue(player.getInventory().countItem(PigmeeFumos.PIGMEE_FUMO_ITEM.get()) == 1, "Return exactly one Pigmee");
        player.getInventory().selected = 8;
        interact(wheel, player);
        h.runAfterDelay(5, () -> {
            h.assertTrue(shaft(h).getSpeed() == 0, "Empty wheel must stop the network");
            h.succeed();
        });
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void fullInventoryDropsThePigmeeWithoutLoss(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h); insert(h, wheel, player);
        for (int i = 0; i < 36; i++) player.getInventory().setItem(i, new ItemStack(Items.COBBLESTONE, 64));
        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY); player.setShiftKeyDown(true);
        wheel.interact(player, InteractionHand.OFF_HAND);
        var drops = drops(h);
        h.assertTrue(drops.stream().mapToInt(e -> e.getItem().is(PigmeeFumos.PIGMEE_FUMO_ITEM.get()) ? e.getItem().getCount() : 0).sum() == 1,
                "Full inventory must drop exactly one Pigmee");
        h.assertTrue(!wheel.hasPigmee(), "Dropped Pigmee must be removed from the wheel");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void breakingDropsWheelAndTheNamedPigmeeExactlyOnce(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h);
        var named = new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get());
        named.set(DataComponents.CUSTOM_NAME, Component.literal("Keep me"));
        player.setItemInHand(InteractionHand.MAIN_HAND, named); interact(wheel, player);
        h.getLevel().destroyBlock(wheel.getBlockPos(), true);
        var drops = drops(h);
        h.assertTrue(drops.stream().filter(e -> e.getItem().is(CreateIntegration.RUNNING_WHEEL_ITEM.get())).count() == 1,
                "Survival break must drop one wheel");
        var pigmee = drops.stream().filter(e -> e.getItem().is(PigmeeFumos.PIGMEE_FUMO_ITEM.get())).toList();
        h.assertTrue(pigmee.size() == 1 && pigmee.getFirst().getItem().getCount() == 1
                && Component.literal("Keep me").equals(pigmee.getFirst().getItem().get(DataComponents.CUSTOM_NAME)),
                "Destruction must preserve the Pigmee and its name exactly once");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void emptyWheelWrongItemsAndCreativeFoodAreHandled(GameTestHelper h) {
        var wheel = wheel(h); var player = player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 2)); interact(wheel, player);
        h.assertTrue(player.getMainHandItem().getCount() == 2 && wheel.boost() == WheelBoost.NONE, "No food consumed without a Pigmee");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get())); interact(wheel, player);
        h.assertTrue(!wheel.hasPigmee(), "This wheel accepts ordinary Pigmee only");
        player.setGameMode(GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get())); interact(wheel, player);
        h.assertTrue(wheel.hasPigmee() && player.getMainHandItem().getCount() == 1, "Creative insertion must not consume the held item");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_CARROT)); interact(wheel, player);
        h.assertTrue(player.getMainHandItem().getCount() == 1 && wheel.boost() == WheelBoost.GOLDEN_CARROT,
                "Creative food must apply its boost without consuming the held item");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void horizontalOrientationsConnectOnlyTheirAxleSides(GameTestHelper h) {
        var block = CreateIntegration.RUNNING_WHEEL.get();
        for (var direction : Direction.Plane.HORIZONTAL) {
            var state = block.defaultBlockState().setValue(RunningWheelBlock.HORIZONTAL_FACING, direction);
            for (var face : Direction.values()) h.assertTrue(block.hasShaftTowards(h.getLevel(), h.absolutePos(POS), state, face)
                    == (face.getAxis() == direction.getClockWise().getAxis()), "Only axle sides should connect");
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void survivalRecipeProducesAnEmptyWheel(GameTestHelper h) {
        var recipe = (CraftingRecipe) h.getLevel().getRecipeManager().byKey(PigmeeCraft.id("pigmee_running_wheel")).orElseThrow().value();
        var planks = new ItemStack(Items.OAK_PLANKS); var shaft = new ItemStack(AllBlocks.SHAFT.get()); var iron = new ItemStack(Items.IRON_INGOT);
        var input = CraftingInput.of(3, 3, List.of(planks, planks, planks, shaft, ItemStack.EMPTY, shaft,
                iron, new ItemStack(AllItems.ANDESITE_ALLOY.get()), iron));
        h.assertTrue(recipe.matches(input, h.getLevel()) && recipe.assemble(input, h.getLevel().registryAccess())
                .is(CreateIntegration.RUNNING_WHEEL_ITEM.get()), "The normal survival recipe must craft a wheel");
        h.succeed();
    }

    private static RunningWheelBlockEntity wheel(GameTestHelper h) {
        h.setBlock(POS, CreateIntegration.RUNNING_WHEEL.get());
        h.setBlock(SHAFT, AllBlocks.SHAFT.getDefaultState().setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X));
        return (RunningWheelBlockEntity) h.getBlockEntity(POS);
    }
    private static KineticBlockEntity shaft(GameTestHelper h) { return (KineticBlockEntity) h.getBlockEntity(SHAFT); }
    private static FakePlayer player(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "WheelTest"));
        player.setPos(Vec3.atCenterOf(h.absolutePos(POS))); player.setGameMode(GameType.SURVIVAL); return player;
    }
    private static void insert(GameTestHelper h, RunningWheelBlockEntity wheel, FakePlayer player) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), 3));
        interact(wheel, player);
        h.assertTrue(wheel.hasPigmee() && player.getMainHandItem().getCount() == 2, "Insertion must consume exactly one Pigmee");
    }
    private static void feed(GameTestHelper h, RunningWheelBlockEntity wheel, FakePlayer player, Item food) {
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(food, 3)); interact(wheel, player);
        h.assertTrue(player.getMainHandItem().getCount() == 2, "Feeding must consume exactly one item");
    }
    private static void interact(RunningWheelBlockEntity wheel, FakePlayer player) {
        var hit = new BlockHitResult(Vec3.atCenterOf(wheel.getBlockPos()), Direction.NORTH, wheel.getBlockPos(), false);
        wheel.getBlockState().useItemOn(player.getMainHandItem(), wheel.getLevel(), player, InteractionHand.MAIN_HAND, hit);
    }
    private static List<ItemEntity> drops(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(h.absolutePos(POS)).inflate(2));
    }
    private static float handCrankCapacity() { return (float) BlockStressValues.getCapacity(AllBlocks.HAND_CRANK.get()); }
    private static void assertOutput(GameTestHelper h, RunningWheelBlockEntity wheel, int speed, float capacityPerRpm) {
        float baseSpeed = AllBlocks.HAND_CRANK.get().getRotationSpeed();
        h.assertTrue(wheel.getGeneratedSpeed() == baseSpeed * speed, "Generated speed multiplier mismatch");
        h.assertTrue(wheel.calculateAddedStressCapacity() == capacityPerRpm, "Unit stress multiplier mismatch");
        h.assertTrue(wheel.getOrCreateNetwork().calculateCapacity() == baseSpeed * speed * capacityPerRpm,
                "Actual Create network capacity mismatch");
    }
}
