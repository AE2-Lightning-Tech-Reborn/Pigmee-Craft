package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;

import appeng.capabilities.Capabilities;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageHelper;
import appeng.core.definitions.AEBlocks;
import appeng.core.sync.packets.FillCraftingGridFromRecipePacket;
import appeng.menu.SlotSemantics;
import appeng.menu.slot.CraftingTermSlot;
import appeng.helpers.InventoryAction;
import appeng.parts.reporting.CraftingTerminalPart;
import com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;
import java.util.ArrayList;
import java.util.UUID;
import io.netty.buffer.Unpooled;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.FakePlayer;

/** Real-world regression tests; jdb sources are excluded from the published jar. */
@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeSynthesisStationGameTests {
    private static final BlockPos STATION = new BlockPos(2, 2, 2);
    private static final BlockPos SOURCE = STATION.below();

    private static PigmeeSynthesisStationBlockEntity station(GameTestHelper helper) {
        helper.setBlock(STATION, Ae2Blocks.PIGMEE_SYNTHESIS_STATION.get());
        return (PigmeeSynthesisStationBlockEntity) helper.getBlockEntity(STATION);
    }

    private static FakePlayer player(GameTestHelper helper) {
        var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "PigmeeStationQA"));
        player.setGameMode(GameType.SURVIVAL);
        var position = helper.absolutePos(STATION);
        player.setPos(position.getX() + 0.5, position.getY() + 1, position.getZ() + 0.5);
        player.getInventory().clearContent();
        return player;
    }

    private static FillCraftingGridFromRecipePacket craftingTablePacket() {
        var buffer = new FriendlyByteBuf(Unpooled.buffer());
        try {
            buffer.writeBoolean(true);
            buffer.writeResourceLocation(new ResourceLocation("minecraft", "crafting_table"));
            buffer.writeInt(9);
            for (int slot = 0; slot < 9; slot++) {
                buffer.writeItem(ItemStack.EMPTY);
            }
            buffer.writeBoolean(false);
            return new FillCraftingGridFromRecipePacket(buffer);
        } finally {
            buffer.release();
        }
    }

    @GameTest(template = "pigmee_station_empty")
    public static void liveStorageAndPower(GameTestHelper helper) {
        var host = station(helper);
        var inventory = host.getInventory();
        var key = AEItemKey.of(Items.IRON_INGOT);
        var action = IActionSource.empty();
        helper.assertTrue(!host.isConnected(), "Empty station must be disconnected");
        helper.setBlock(SOURCE, Blocks.CHEST);
        var chest = (ChestBlockEntity) helper.getBlockEntity(SOURCE);
        chest.setItem(0, new ItemStack(Items.IRON_INGOT, 16));
        helper.assertTrue(host.getInventory() == inventory, "Menu storage identity must remain stable");
        helper.assertTrue(inventory.getAvailableStacks().get(key) == 16, "Attached chest must appear without reopening");
        helper.assertTrue(StorageHelper.poweredExtraction(host, inventory, key, 3, action) == 3,
                "Standalone extraction must need no AE network");
        helper.assertTrue(chest.getItem(0).getCount() == 13, "Extraction must debit the real chest");
        helper.assertTrue(inventory.insert(key, 2, Actionable.SIMULATE, action) == 2, "Simulated insertion");
        helper.assertTrue(chest.getItem(0).getCount() == 13, "Simulation must not mutate chest");
        helper.setBlock(SOURCE, Blocks.AIR);
        helper.assertTrue(inventory.extract(key, 64, Actionable.MODULATE, action) == 0,
                "Removed chest must not remain accessible through an open menu");
        helper.setBlock(SOURCE, Blocks.CHEST);
        helper.assertTrue(inventory.getAvailableStacks().get(key) == 0, "Replacement chest must be empty");
        helper.assertTrue(StorageHelper.poweredInsert(host, inventory, key, 4, action) == 4,
                "Standalone insertion must work");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void rejectsMeInterface(GameTestHelper helper) {
        var host = station(helper);
        helper.setBlock(SOURCE, AEBlocks.INTERFACE.block());
        helper.runAfterDelay(5, () -> {
            var capability = helper.getLevel().getBlockEntity(
                    helper.absolutePos(SOURCE)).getCapability(Capabilities.STORAGE, Direction.UP);
            helper.assertTrue(capability.isPresent(), "Fixture must actually expose ME_STORAGE");
            helper.assertTrue(!host.isConnected(), "ME interface must be rejected");
            helper.assertTrue(host.getInventory().insert(AEItemKey.of(Items.IRON_INGOT), 1,
                    Actionable.MODULATE, IActionSource.empty()) == 0, "ME interface must not accept station writes");
            helper.setBlock(STATION.east(), Blocks.CHEST);
            helper.assertTrue(host.isConnected(), "Rejected side must not hide another valid source");
            helper.succeed();
        });
    }

    @GameTest(template = "pigmee_station_empty")
    public static void menuCraftingAndPersistence(GameTestHelper helper) {
        var host = station(helper);
        var matrix = host.getSubInventory(CraftingTerminalPart.INV_CRAFTING);
        helper.assertTrue(matrix.size() == 9, "AE2 crafting inventory ID must resolve all nine slots");
        matrix.setItemDirect(0, new ItemStack(Items.OAK_LOG, 2));
        var player = player(helper);
        var menu = new PigmeeSynthesisStationMenu(1, player.getInventory(), host);
        helper.assertTrue(menu.getCraftingMatrix() == matrix, "Menu must use the persistent matrix");
        var output = menu.getSlots(SlotSemantics.CRAFTING_RESULT).get(0);
        helper.assertTrue(output.getItem().is(Items.OAK_PLANKS) && output.getItem().getCount() == 4,
                "Crafting terminal must resolve the real vanilla recipe");
        player.containerMenu = menu;
        ((CraftingTermSlot) output).doClick(InventoryAction.CRAFT_ITEM, player);
        helper.assertTrue(menu.getCarried().is(Items.OAK_PLANKS) && menu.getCarried().getCount() == 4,
                "Taking the result must craft four planks");
        helper.assertTrue(matrix.getStackInSlot(0).getCount() == 1, "Crafting must consume one log");
        matrix.setItemDirect(0, new ItemStack(Items.OAK_LOG, 2));
        var tag = new CompoundTag();
        host.saveAdditional(tag);
        host.clearContent();
        helper.assertTrue(matrix.getStackInSlot(0).isEmpty(), "Clear content must clear the grid");
        host.loadTag(tag);
        helper.assertTrue(matrix.getStackInSlot(0).getCount() == 2, "NBT round trip must retain grid items");
        var drops = new ArrayList<ItemStack>();
        host.addAdditionalDrops(helper.getLevel(), helper.absolutePos(STATION), drops);
        helper.assertTrue(drops.size() == 1 && drops.get(0).getCount() == 2, "Grid contents must drop on removal");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void recipeTransferUsesAdjacentStorageWithoutNetwork(GameTestHelper helper) {
        var host = station(helper);
        helper.setBlock(SOURCE, Blocks.CHEST);
        var chest = (ChestBlockEntity) helper.getBlockEntity(SOURCE);
        chest.setItem(0, new ItemStack(Items.OAK_PLANKS, 4));
        var matrix = host.getSubInventory(CraftingTerminalPart.INV_CRAFTING);
        matrix.setItemDirect(0, new ItemStack(Items.OAK_LOG, 2));
        var player = player(helper);
        var menu = new PigmeeSynthesisStationMenu(1, player.getInventory(), host);
        player.containerMenu = menu;
        var packet = craftingTablePacket();
        packet.serverPacketData(player);
        packet.serverPacketData(player);
        for (int slot : new int[] {0, 1, 3, 4}) {
            var stack = matrix.getStackInSlot(slot);
            helper.assertTrue(stack.is(Items.OAK_PLANKS) && stack.getCount() == 1, "Recipe fills each required slot once");
        }
        helper.assertTrue(host.getInventory().getAvailableStacks().get(AEItemKey.of(Items.OAK_PLANKS)) == 0,
                "Recipe consumes exactly four adjacent planks");
        helper.assertTrue(host.getInventory().getAvailableStacks().get(AEItemKey.of(Items.OAK_LOG)) == 2,
                "Previous matrix contents return to adjacent storage");
        helper.assertTrue(menu.getSlots(SlotSemantics.CRAFTING_RESULT).get(0).getItem().is(Items.CRAFTING_TABLE),
                "Transferred recipe updates the real crafting result");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void recipeTransferPreservesPartialReturnsWithFullInventories(GameTestHelper helper) {
        var host = station(helper);
        helper.setBlock(SOURCE, Blocks.CHEST);
        var chest = (ChestBlockEntity) helper.getBlockEntity(SOURCE);
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.STONE, 64));
        }
        chest.setItem(0, new ItemStack(Items.COAL, 63));
        var matrix = host.getSubInventory(CraftingTerminalPart.INV_CRAFTING);
        matrix.setItemDirect(0, new ItemStack(Items.COAL, 2));
        var player = player(helper);
        for (int slot = 0; slot < player.getInventory().items.size(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
        }
        var menu = new PigmeeSynthesisStationMenu(1, player.getInventory(), host);
        player.containerMenu = menu;
        var packet = craftingTablePacket();
        packet.serverPacketData(player);
        helper.assertTrue(chest.getItem(0).is(Items.COAL) && chest.getItem(0).getCount() == 64,
                "Adjacent storage accepts only one returned coal");
        helper.assertTrue(matrix.getStackInSlot(0).is(Items.COAL) && matrix.getStackInSlot(0).getCount() == 1,
                "Unaccepted coal stays in the crafting matrix");
        helper.assertTrue(player.getInventory().countItem(Items.COAL) == 0,
                "A full player inventory cannot silently receive the remainder");
        helper.succeed();
    }
}
