package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.create.CreateIntegration;
import com.moakiee.pigmeecraft.integration.create.RunningWheelBlockEntity;
import com.moakiee.pigmeecraft.integration.create.WheelBoost;
import com.moakiee.pigmeecraft.item.PigmeeItemData;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.base.RotatedPillarKineticBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PigmeeCraft.MODID)
@PrefixGameTestTemplate(false)
public final class RunningWheelGameTests {
    private static final BlockPos WHEEL = new BlockPos(2, 2, 2);
    private static final BlockPos SHAFT = WHEEL.east();

    @GameTest(template = "pigmee_station_empty", timeoutTicks = 100)
    public static void pigmeeDrivesShaftAndFoodChangesSpeed(GameTestHelper helper) {
        helper.setBlock(WHEEL, CreateIntegration.RUNNING_WHEEL.get());
        helper.setBlock(SHAFT, BuiltInRegistries.BLOCK.get(new ResourceLocation("create", "shaft")).defaultBlockState()
                .setValue(RotatedPillarKineticBlock.AXIS, Direction.Axis.X));
        var wheel = (RunningWheelBlockEntity) helper.getBlockEntity(WHEEL);
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), 2));
        helper.assertTrue(wheel.interact(player, InteractionHand.MAIN_HAND), "Pigmee can be inserted");
        helper.assertTrue(wheel.hasPigmee() && player.getMainHandItem().getCount() == 1,
                "Insertion consumes one Pigmee");
        float baseSpeed = wheel.getGeneratedSpeed();
        helper.assertTrue(baseSpeed > 0, "Occupied wheel generates rotation");
        helper.runAfterDelay(5, () -> {
            var shaft = (KineticBlockEntity) helper.getBlockEntity(SHAFT);
            helper.assertTrue(shaft.getSpeed() == baseSpeed, "Wheel drives the connected shaft");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.CARROT, 2));
            helper.assertTrue(wheel.interact(player, InteractionHand.MAIN_HAND), "Carrot can be fed");
            helper.assertTrue(player.getMainHandItem().getCount() == 1 && wheel.boost() == WheelBoost.CARROT
                    && wheel.remainingBoostTicks() == 6000 && wheel.getGeneratedSpeed() == baseSpeed * 2,
                    "Carrot consumes one item and doubles output for 6000 ticks");
            helper.runAfterDelay(5, () -> {
                helper.assertTrue(shaft.getSpeed() == baseSpeed * 2, "Carrot speed reaches the shaft");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.HONEY_GLAZED_CARROT.get(), 2));
                wheel.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(player.getMainHandItem().getCount() == 1 && wheel.boost() == WheelBoost.HONEY_GLAZED_CARROT
                        && wheel.remainingBoostTicks() == 12000 && wheel.getGeneratedSpeed() == baseSpeed * 3
                        && wheel.calculateAddedStressCapacity() == 16,
                        "Honey-glazed carrot upgrades speed and capacity for 12000 ticks");
            });
            helper.runAfterDelay(10, () -> {
                helper.assertTrue(shaft.getSpeed() == baseSpeed * 3, "Honey-glazed carrot speed reaches the shaft");
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_CARROT, 2));
                wheel.interact(player, InteractionHand.MAIN_HAND);
                helper.assertTrue(player.getMainHandItem().getCount() == 1 && wheel.boost() == WheelBoost.GOLDEN_CARROT
                        && wheel.remainingBoostTicks() == 12000 && wheel.getGeneratedSpeed() == baseSpeed * 4
                        && wheel.calculateAddedStressCapacity() == 32,
                        "Golden carrot upgrades speed and capacity for 12000 ticks");
                helper.runAfterDelay(5, () -> {
                    helper.assertTrue(shaft.getSpeed() == baseSpeed * 4, "Golden carrot speed reaches the shaft");
                    helper.succeed();
                });
            });
        });
    }

    @GameTest(template = "pigmee_station_empty")
    public static void honeyGlazedCarrotEndsStrikeAndBoosts(GameTestHelper helper) {
        helper.setBlock(WHEEL, CreateIntegration.RUNNING_WHEEL.get());
        var wheel = (RunningWheelBlockEntity) helper.getBlockEntity(WHEEL);
        var player = FakePlayerFactory.getMinecraft(helper.getLevel());
        var pigmee = new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get());
        var cycle = new CompoundTag();
        long now = helper.getLevel().getGameTime();
        cycle.putLong("WorkEndsAt", now);
        cycle.putLong("StrikeEndsAt", now + 12000);
        PigmeeItemData.update(pigmee, data -> data.put("pigmeecraft:running_wheel_lure", cycle));
        player.setItemInHand(InteractionHand.MAIN_HAND, pigmee);
        helper.assertTrue(wheel.interact(player, InteractionHand.MAIN_HAND) && wheel.isStriking(),
                "An inserted Pigmee must retain its active strike");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(PigmeeItems.HONEY_GLAZED_CARROT.get()));
        helper.assertTrue(wheel.interact(player, InteractionHand.MAIN_HAND) && player.getMainHandItem().isEmpty()
                        && wheel.boost() == WheelBoost.HONEY_GLAZED_CARROT && wheel.remainingBoostTicks() == 12000,
                "One honey-glazed carrot must immediately replace a strike with a full boost");
        helper.assertTrue(!PigmeeItemData.read(wheel.removePigmee()).contains("pigmeecraft:running_wheel_lure"),
                "Ending a strike must also clear the lure cycle on the Pigmee");
        helper.succeed();
    }
}
