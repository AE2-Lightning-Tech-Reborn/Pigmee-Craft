package com.moakiee.pigmeecraft.debug;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.MEStorage;
import appeng.api.storage.StorageCells;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.blockentity.storage.MEChestBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import appeng.me.cells.BasicCellInventory;
import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Items;
import com.moakiee.pigmeecraft.item.AdvancedPigmeeStorageCellItem;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class AdvancedPigmeeCellGameTests {
    private static final BlockPos DRIVE = new BlockPos(2,2,2), POWER = DRIVE.west();
    private static final AEItemKey CARROT = AEItemKey.of(Items.CARROT), DIAMOND = AEItemKey.of(Items.DIAMOND);
    private static final IActionSource SOURCE = IActionSource.empty();

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void capacityReallySupports256TypesAndKeepsOtherCellsUnchanged(GameTestHelper h) {
        for (var entry : List.of(new Object[]{Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.toStack(),256},
                new Object[]{Ae2Items.PIGMEE_STORAGE_CELL.toStack(),16}, new Object[]{AEItems.ITEM_CELL_256K.stack(),63})) {
            var stack=(ItemStack)entry[0]; int types=(int)entry[1];
            var inv=StorageCells.getCellInventory(stack,null);
            for(int i=0;i<=types;i++) {
                var stone=new ItemStack(Items.STONE); stone.set(DataComponents.CUSTOM_NAME,Component.literal("Type "+i));
                h.assertTrue(inv.insert(AEItemKey.of(stone),1,Actionable.MODULATE,SOURCE)==(i<types?1:0),"type limit "+types+", insertion "+i);
            }
            inv.persist();
            var reloaded=StorageCells.getCellInventory(ItemStack.parse(h.getLevel().registryAccess(),stack.save(h.getLevel().registryAccess())).orElseThrow(),null);
            h.assertTrue(reloaded.getAvailableStacks().size()==types,"all types survive item save/load");
        }
        var inv=(BasicCellInventory)StorageCells.getCellInventory(Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.toStack(),null);
        h.assertTrue(inv.getTotalBytes()==262144,"256 KiB bytes");
        h.assertTrue(inv.insert(CARROT,Long.MAX_VALUE,Actionable.MODULATE,SOURCE)==(262144L-512)*8,"byte accounting includes type overhead");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void recipeDisassemblyAndRoundedMeals(GameTestHelper h) {
        var recipe=(CraftingRecipe)h.getLevel().getRecipeManager().byKey(PigmeeCraft.id("advanced_pigmee_storage_cell")).orElseThrow().value();
        var input=CraftingInput.of(3,1,List.of(Ae2Items.PIGMEE_ITEM_CELL_HOUSING.toStack(),Ae2Items.PIGMEE_STORAGE_COMPONENT.toStack(),AEItems.CELL_COMPONENT_256K.stack()));
        h.assertTrue(recipe.matches(input,h.getLevel()),"advanced recipe matches");
        h.assertTrue(recipe.assemble(input,h.getLevel().registryAccess()).is(Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.get()),"recipe result");
        var returns=appeng.recipes.game.StorageCellDisassemblyRecipe.getDisassemblyResult(h.getLevel(),Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.get());
        h.assertTrue(returns.size()==3&&returns.stream().anyMatch(s->s.is(AEItems.CELL_COMPONENT_256K.asItem())),"disassembly returns all ingredients");
        for(long[] sample:new long[][]{{0,0},{1,1},{64,1},{100,1},{101,2},{200,2},{201,3},{Long.MAX_VALUE,92233720368547759L}})
            h.assertTrue(AdvancedPigmeeStorageCellItem.mealSize(sample[0])==sample[1],"ceil meal "+sample[0]);
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=140)
    public static void driveEatsIndependentlyEvery20TicksAndInvalidatesNetworkCache(GameTestHelper h) {
        var drive=poweredDrive(h);
        h.runAfterDelay(40,()->{
            h.assertTrue(drive.isPowered(),"drive powered");
            drive.getInternalInventory().setItemDirect(0,cell(101,0));
            drive.getInternalInventory().setItemDirect(1,cell(1000,0));
            var ordinary=Ae2Items.PIGMEE_STORAGE_CELL.toStack();var inv=StorageCells.getCellInventory(ordinary,null);
            inv.insert(CARROT,100,Actionable.MODULATE,SOURCE);inv.persist();drive.getInternalInventory().setItemDirect(2,ordinary);
            h.assertTrue(drive.getMainNode().getGrid().getStorageService().getCachedInventory().get(CARROT)==1201,"initial cache");
            h.runAfterDelay(19,()->h.assertTrue(count(drive.getCellInventory(0),CARROT)==101,"no early meal"));
            h.runAfterDelay(20,()->{
                h.assertTrue(count(drive.getCellInventory(0),CARROT)==99,"101 costs2");
                h.assertTrue(count(drive.getCellInventory(1),CARROT)==990,"1000 costs10 and no64 cap");
                h.assertTrue(count(drive.getCellInventory(2),CARROT)==100,"ordinary cell does not eat");
                h.assertTrue(drive.getMainNode().getGrid().getStorageService().getCachedInventory().get(CARROT)==1189,"network cache reflects consumed items");
            });
            h.runAfterDelay(40,()->{h.assertTrue(count(drive.getCellInventory(0),CARROT)==98,"next meal uses current amount");h.succeed();});
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=120)
    public static void namedCarrotsAreSummedBeforeRoundingAndRefillsUseLiveInventory(GameTestHelper h) {
        var drive=poweredDrive(h);
        h.runAfterDelay(40,()->{
            var stack=cell(101,0);var inv=StorageCells.getCellInventory(stack,null);
            var named=new ItemStack(Items.CARROT);named.set(DataComponents.CUSTOM_NAME,Component.literal("snack"));
            var key=AEItemKey.of(named);inv.insert(key,101,Actionable.MODULATE,SOURCE);inv.persist();
            drive.getInternalInventory().setItemDirect(0,stack);
            h.runAfterDelay(20,()->{
                var live=drive.getCellInventory(0);
                h.assertTrue(count(live,CARROT)+count(live,key)==199,"202 mixed carrots costs3, not4");
                drive.getMainNode().getGrid().getStorageService().getInventory().insert(CARROT,101,Actionable.MODULATE,SOURCE);
            });
            h.runAfterDelay(40,()->{var live=drive.getCellInventory(0);h.assertTrue(count(live,CARROT)+count(live,key)==297,"refill300 costs3");h.succeed();});
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=120)
    public static void starvationDestroysContentsWithoutBorrowingOrGhostInventory(GameTestHelper h) {
        var drive=poweredDrive(h);
        h.runAfterDelay(40,()->{
            drive.getInternalInventory().setItemDirect(0,cell(1,64));
            drive.getInternalInventory().setItemDirect(1,cell(1000,0));
            var stale=drive.getCellInventory(0);
            var emptyFood=cell(0,32);var emptyInv=StorageCells.getCellInventory(emptyFood,null);
            emptyInv.insert(AEItemKey.of(Items.GOLDEN_CARROT),64,Actionable.MODULATE,SOURCE);emptyInv.persist();
            drive.getInternalInventory().setItemDirect(2,emptyFood);
            drive.getMainNode().getGrid().getStorageService().getCachedInventory();
            h.runAfterDelay(20,()->{
                h.assertTrue(drive.getInternalInventory().getStackInSlot(0).isEmpty()&&drive.getInternalInventory().getStackInSlot(2).isEmpty(),"last carrot and no regular carrot both die");
                h.assertTrue(count(drive.getCellInventory(1),CARROT)==990,"other cell only pays own meal");
                h.assertTrue(stale.getAvailableStacks().isEmpty(),"cached removed handler emptied");
                h.assertTrue(stale.insert(DIAMOND,1,Actionable.MODULATE,SOURCE)==0,"stale handler rejects inserts");
                h.assertTrue(drive.getMainNode().getGrid().getStorageService().getCachedInventory().get(DIAMOND)==0,"no terminal ghosts");
                h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(h.absolutePos(DRIVE)).inflate(2)).isEmpty(),"no cell or contents dropped");
                h.succeed();
            });
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=180)
    public static void removalAndItemReloadPreservePartialSecondWithoutOfflineCatchup(GameTestHelper h) {
        var drive=poweredDrive(h);
        h.runAfterDelay(40,()->{
            drive.getInternalInventory().setItemDirect(0,cell(100,0));
            h.runAfterDelay(9,()->{
                var removed=drive.getInternalInventory().extractItem(0,1,false);
                var restored=ItemStack.parse(h.getLevel().registryAccess(),removed.save(h.getLevel().registryAccess())).orElseThrow();
                h.runAfterDelay(60,()->{
                    h.assertTrue(count(StorageCells.getCellInventory(restored,null),CARROT)==100,"item storage pauses hunger");
                    drive.getInternalInventory().setItemDirect(0,restored);
                    h.runAfterDelay(10,()->h.assertTrue(count(drive.getCellInventory(0),CARROT)==100,"partial second not complete"));
                    h.runAfterDelay(11,()->{h.assertTrue(count(drive.getCellInventory(0),CARROT)==99,"nine plus eleven active ticks, no catchup");h.succeed();});
                });
            });
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=160)
    public static void unpoweredDrivePausesAndStartsOnlyWhenPowered(GameTestHelper h) {
        h.setBlock(DRIVE,AEBlocks.DRIVE.block());DriveBlockEntity drive=h.getBlockEntity(DRIVE);
        drive.getInternalInventory().setItemDirect(0,cell(100,0));
        h.runAfterDelay(60,()->{
            h.assertTrue(!drive.isPowered(),"no power fixture");
            h.assertTrue(count(StorageCells.getCellInventory(drive.getInternalInventory().getStackInSlot(0),null),CARROT)==100,"no unpowered hunger");
            h.setBlock(POWER,AEBlocks.CREATIVE_ENERGY_CELL.block());
            h.succeedWhen(()->h.assertTrue(count(drive.getCellInventory(0),CARROT)<100,"starts eating when powered"));
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=300)
    public static void runningDrivePausesAfterPowerLossAndResumesWithoutCatchup(GameTestHelper h) {
        var drive=poweredDrive(h);
        h.runAfterDelay(40,()->{
            drive.getInternalInventory().setItemDirect(0,cell(1000,0));
            h.runAfterDelay(9,()->{
                h.setBlock(POWER,Blocks.AIR);
                long[] paused={0};
                h.startSequence().thenWaitUntil(()->h.assertTrue(!drive.isPowered(),"grid loses power"))
                        .thenExecute(()->paused[0]=count(drive.getCellInventory(0),CARROT))
                        .thenIdle(60)
                        .thenExecute(()->{
                            h.assertTrue(count(drive.getCellInventory(0),CARROT)==paused[0],"power loss stops existing hunger timer");
                            h.setBlock(POWER,AEBlocks.CREATIVE_ENERGY_CELL.block());
                        })
                        .thenWaitUntil(()->h.assertTrue(count(drive.getCellInventory(0),CARROT)<paused[0],"feeding resumes"))
                        .thenExecute(()->h.assertTrue(count(drive.getCellInventory(0),CARROT)==paused[0]-AdvancedPigmeeStorageCellItem.mealSize(paused[0]),"only one meal after reconnect, no catchup"))
                        .thenSucceed();
            });
        });
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty", timeoutTicks=140)
    public static void chestOnInternalBatteryEatsAndDiesWithoutNetworkPower(GameTestHelper h) {
        h.setBlock(DRIVE,AEBlocks.ME_CHEST.block());MEChestBlockEntity chest=h.getBlockEntity(DRIVE);
        h.runAfterDelay(40,()->{
            chest.injectAEPower(1000,Actionable.MODULATE);
            h.assertTrue(chest.isPowered(),"local battery powers chest");
            chest.setCell(cell(2,64));
            h.runAfterDelay(20,()->{
                h.assertTrue(count(chest.getCellInventory(0),CARROT)==1,"chest first meal");
                h.assertTrue(count(chest.getCellInventory(0),DIAMOND)==64,"other items remain until death");
            });
            h.runAfterDelay(40,()->{
                h.assertTrue(chest.getCell().isEmpty(),"chest last carrot destroys cell");
                h.assertTrue(chest.getMainNode().getGrid().getStorageService().getCachedInventory().get(DIAMOND)==0,"chest cache emptied");
                h.succeed();
            });
        });
    }

    private static DriveBlockEntity poweredDrive(GameTestHelper h) {
        h.setBlock(POWER,AEBlocks.CREATIVE_ENERGY_CELL.block());h.setBlock(DRIVE,AEBlocks.DRIVE.block());return h.getBlockEntity(DRIVE);
    }
    static ItemStack cell(long carrots,long diamonds) {
        var cell=Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.toStack();var inv=StorageCells.getCellInventory(cell,null);
        if(carrots>0)inv.insert(CARROT,carrots,Actionable.MODULATE,SOURCE);
        if(diamonds>0)inv.insert(DIAMOND,diamonds,Actionable.MODULATE,SOURCE);
        inv.persist();return cell;
    }
    private static long count(MEStorage inv,AEItemKey key) { return inv==null?0:inv.getAvailableStacks().get(key); }
}
