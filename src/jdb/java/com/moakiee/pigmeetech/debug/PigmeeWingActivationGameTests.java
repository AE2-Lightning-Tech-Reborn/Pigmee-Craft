package com.moakiee.pigmeetech.debug;

import com.moakiee.ae2lt.block.FumoBlock;
import com.moakiee.ae2lt.blockentity.FumoBlockEntity;
import com.moakiee.ae2lt.registry.ModFumos;
import com.moakiee.pigmeetech.PigmeeTech;
import com.moakiee.pigmeetech.registry.PigmeeFumos;
import com.moakiee.pigmeetech.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;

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
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeetech")
@PrefixGameTestTemplate(false)
public final class PigmeeWingActivationGameTests {
    @GameTest(templateNamespace = "pigmeetech", template = "pigmee_station_empty")
    public static void fourStonesAndStickMakeWingsAndInstallOnPigmee(GameTestHelper h) {
        var empty = ItemStack.EMPTY;
        var stone = new ItemStack(Items.STONE);
        var input = CraftingInput.of(3, 3, List.of(empty, stone, empty, stone,
                new ItemStack(Items.STICK), stone, empty, stone, empty));
        var recipe = h.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, h.getLevel()).orElseThrow();
        var wings = recipe.value().assemble(input, h.getLevel().registryAccess());
        h.assertTrue(wings.is(PigmeeItems.WOODEN_PIGMEE_WINGS.get()) && wings.getCount() == 1, "Wrong wing recipe result");
        var pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, ModFumos.PIGMEE_FUMO.get().defaultBlockState()
                .setValue(FumoBlock.FACING, Direction.EAST).setValue(FumoBlock.WATERLOGGED, true));
        FumoBlockEntity original = h.getBlockEntity(pos);
        original.setCustomName(Component.literal("Test Pigmee"));
        original.toggleSpinning();
        var player = player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND, wings);
        var hit = new BlockHitResult(Vec3.atCenterOf(h.absolutePos(pos)), Direction.UP, h.absolutePos(pos), false);
        var result = wings.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
        h.assertTrue(result.consumesAction() && wings.isEmpty(), "Installation must consume exactly one wing item");
        var state = h.getBlockState(pos);
        h.assertTrue(state.is(PigmeeFumos.WINGED_PIGMEE_FUMO.get())
                && state.getValue(FumoBlock.FACING) == Direction.EAST && state.getValue(FumoBlock.WATERLOGGED),
                "Installation lost block properties");
        FumoBlockEntity converted = h.getBlockEntity(pos);
        h.assertTrue(converted.isSpinning() && converted.getCustomName().getString().equals("Test Pigmee"),
                "Installation lost name/spinning state");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeetech", template = "pigmee_station_empty", timeoutTicks = 600)
    public static void realFullHeightFallActivatesAndReturns(GameTestHelper h) {
        var level = h.getLevel();
        var column = h.absolutePos(new BlockPos(2, 1, 2));
        for (int y = level.getMinBuildHeight() + 1; y < level.getMaxBuildHeight(); y++) {
            level.setBlock(new BlockPos(column.getX(), y, column.getZ()), Blocks.AIR.defaultBlockState(), 3);
        }
        level.setBlock(new BlockPos(column.getX(), level.getMinBuildHeight(), column.getZ()), Blocks.BEDROCK.defaultBlockState(), 3);
        var player = player(h);
        var item = toss(h, player, level.getMaxBuildHeight() + 0.5);
        item.setPos(column.getX() + 0.5, item.getY(), column.getZ() + 0.5);
        // Re-arm at the real start position; all subsequent ticks are vanilla item physics.
        NeoForge.EVENT_BUS.post(new ItemTossEvent(item, player));
        item.setDeltaMovement(Vec3.ZERO);
        level.addFreshEntity(item);
        h.succeedWhen(() -> {
            h.assertTrue(item.isRemoved(), "Trial has not finished yet");
            var result = player.getInventory().items.stream()
                    .filter(s -> s.is(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get())).findFirst().orElseThrow();
            h.assertTrue(result.getCount() == 1 && result.getHoverName().getString().equals("Trial Pigmee"),
                    "Activation lost item count/name");
            // NeoForge deliberately suppresses advancement awards for FakePlayer.
            // The client probe verifies the real player's advancement and toast.
        });
    }

    @GameTest(templateNamespace = "pigmeetech", template = "pigmee_station_empty")
    public static void lowDropsAndTeleportingCannotActivate(GameTestHelper h) {
        var player = player(h);
        var low = toss(h, player, h.getLevel().getMinBuildHeight() + 2);
        low.setPos(low.getX(), h.getLevel().getMinBuildHeight() + 1, low.getZ());
        postTick(low);
        h.assertTrue(low.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get()), "Low drop activated wings");
        var teleported = toss(h, player, h.getLevel().getMaxBuildHeight());
        teleported.setPos(teleported.getX(), h.getLevel().getMinBuildHeight() + 1, teleported.getZ());
        postTick(teleported);
        h.assertTrue(teleported.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get()), "Teleport bypassed fall trial");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeetech", template = "pigmee_station_empty")
    public static void landingAndPickupResetTheTrial(GameTestHelper h) {
        var player = player(h);
        var item = toss(h, player, h.getLevel().getMaxBuildHeight());
        item.setOnGround(true);
        postTick(item);
        item.setOnGround(false);
        stepToBottom(item, h);
        h.assertTrue(item.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get()), "Landing preserved trial progress");
        var pickedUp = toss(h, player, h.getLevel().getMaxBuildHeight());
        var redropped = new ItemEntity(h.getLevel(), pickedUp.getX(), h.getLevel().getMaxBuildHeight() - 10,
                pickedUp.getZ(), pickedUp.getItem().copy());
        NeoForge.EVENT_BUS.post(new ItemTossEvent(redropped, player));
        stepToBottom(redropped, h);
        h.assertTrue(redropped.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get()), "Inventory transfer preserved fall progress");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeetech", template = "pigmee_station_empty")
    public static void evenShortSameDimensionTeleportsInterruptTheTrial(GameTestHelper h) {
        var player = player(h);
        var item = toss(h, player, h.getLevel().getMaxBuildHeight());
        item.teleportTo(item.getX() + 0.25, item.getY(), item.getZ());
        stepToBottom(item, h);
        h.assertTrue(item.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get()),
                "Short teleport must interrupt even when it does not reduce the fall distance");
        var repositioned = toss(h, player, h.getLevel().getMaxBuildHeight());
        repositioned.setPos(repositioned.getX(), repositioned.getY() - 0.25, repositioned.getZ());
        NeoForge.EVENT_BUS.post(new EntityTickEvent.Pre(repositioned));
        stepToBottom(repositioned, h);
        h.assertTrue(repositioned.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get()),
                "Direct relocation between ticks must interrupt too");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeetech", template = "pigmee_station_empty")
    public static void dimensionTeleportCannotCarryTrialProgress(GameTestHelper h) {
        var item = toss(h, player(h), h.getLevel().getMaxBuildHeight());
        var destination = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.END);
        var moved = (ItemEntity) item.changeDimension(new net.minecraft.world.level.portal.DimensionTransition(
                destination, new Vec3(0.5, destination.getMaxBuildHeight(), 0.5), Vec3.ZERO,
                0, 0, net.minecraft.world.level.portal.DimensionTransition.DO_NOTHING));
        h.assertTrue(moved != null, "Teleport did not preserve the entity");
        while (moved.getY() > destination.getMinBuildHeight() + 1 && !moved.isRemoved()) {
            moved.setPos(moved.getX(), moved.getY() - 1, moved.getZ());
            postTick(moved);
        }
        h.assertTrue(moved.getItem().is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get()),
                "Cross-dimension teleport preserved wing-trial progress");
        moved.discard();
        h.succeed();
    }

    private static void stepToBottom(ItemEntity item, GameTestHelper h) {
        while (item.getY() > h.getLevel().getMinBuildHeight() + 1 && !item.isRemoved()) {
            item.setPos(item.getX(), item.getY() - 1, item.getZ());
            postTick(item);
        }
    }

    private static ItemEntity toss(GameTestHelper h, net.minecraft.server.level.ServerPlayer player, double y) {
        var pos = h.absolutePos(new BlockPos(2, 1, 2));
        var stack = PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.toStack();
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("Trial Pigmee"));
        var item = new ItemEntity(h.getLevel(), pos.getX() + 0.5, y, pos.getZ() + 0.5, stack);
        NeoForge.EVENT_BUS.post(new ItemTossEvent(item, player));
        return item;
    }

    private static void postTick(ItemEntity item) { NeoForge.EVENT_BUS.post(new EntityTickEvent.Post(item)); }

    private static FakePlayer player(GameTestHelper h) {
        var player = new FakePlayer(h.getLevel(), new GameProfile(UUID.randomUUID(), "PigmeeWingQA"));
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }
}
