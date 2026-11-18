package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.*;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import com.moakiee.pigmeecraft.network.PigmeeAccountSyncPacket;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.math.BigInteger;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeBankGameTests {
    private static final BlockPos POS = new BlockPos(1, 1, 1);
    private static BigInteger units(long count) { return PigmeeBankLedger.UNIT.multiply(BigInteger.valueOf(count)); }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void shiftDepositIsImmediateAndRejectsOtherTypes(GameTestHelper h) {
        var bank=bank(h); var player=player(h); var menu=new PigmeeBankMenu(1,player.getInventory(),bank);
        player.getInventory().setItem(9,new ItemStack(Items.DIAMOND,64));
        menu.clicked(2,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(bank.principalUnits().equals(units(64)) && bank.available().intValueExact()==32,
                "Shift-click must deposit and charge immediately");
        player.getInventory().setItem(9,new ItemStack(Items.GOLD_INGOT,64));
        menu.clicked(2,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(player.getInventory().getItem(9).getCount()==64,"Second item type must stay in inventory");
        var named=new ItemStack(Items.DIAMOND); named.set(DataComponents.CUSTOM_NAME,Component.literal("other"));
        h.assertTrue(!bank.deposit(named) && named.getCount()==1,"Components must also match");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void userExampleRightClickTwentyFiveLeavesFiftyPrincipal(GameTestHelper h) {
        var bank=bank(h); var player=player(h); deposit(h,bank,64); deposit(h,bank,36);
        var menu=new PigmeeBankMenu(1,player.getInventory(),bank);
        menu.clicked(0,1,ClickType.PICKUP,player);
        h.assertTrue(menu.getCarried().getCount()==25,"Half of the 50-item output must be 25");
        h.assertTrue(bank.principalUnits().equals(units(50)) && bank.returnRate()==500_000,
                "Partial withdrawal must leave 50 principal at the same rate");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void fullInventoryAndPartialSpaceOnlyDebitWhatFits(GameTestHelper h) {
        var bank=bank(h); var player=player(h); deposit(h,bank,64); deposit(h,bank,36);
        for(int i=0;i<36;i++)player.getInventory().setItem(i,new ItemStack(Items.COBBLESTONE,64));
        var menu=new PigmeeBankMenu(1,player.getInventory(),bank);
        menu.clicked(0,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(bank.principalUnits().equals(units(100)),"Full inventory must not debit anything");
        player.getInventory().setItem(9,new ItemStack(Items.DIAMOND,54));
        menu.clicked(0,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(bank.principalUnits().equals(units(80)) && player.getInventory().getItem(9).getCount()==64,
                "Only the ten items that fit may be debited");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void numberKeyCannotDuplicateVirtualOutput(GameTestHelper h) {
        var bank=bank(h); var player=player(h); deposit(h,bank,64);
        var menu=new PigmeeBankMenu(1,player.getInventory(),bank);
        menu.clicked(0,2,ClickType.SWAP,player);
        h.assertTrue(player.getInventory().getItem(2).getCount()==32 && !bank.hasFunds(),"Number key must debit virtual output");
        menu.clicked(0,3,ClickType.SWAP,player);
        h.assertTrue(player.getInventory().getItem(3).isEmpty(),"Second swap must not duplicate");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void hugeAmountsRoundTripThroughSaveAndNetwork(GameTestHelper h) {
        var bank=bank(h); deposit(h,bank,64);
        var tag=bank.saveWithoutMetadata(h.getLevel().registryAccess());
        String huge=BigInteger.TEN.pow(80).multiply(PigmeeBankLedger.UNIT).toString();
        tag.getCompound("Ledger").putString("Principal",huge);
        bank.loadWithComponents(tag,h.getLevel().registryAccess());
        h.assertTrue(bank.principalUnits().toString().equals(huge),"NBT must preserve values above long range");
        var packet=new PigmeeAccountSyncPacket(1,huge,bank.expectedUnits().toString(),bank.returnRate(),false,bank.storedType(),FluidStack.EMPTY);
        var buffer=new RegistryFriendlyByteBuf(Unpooled.buffer(),h.getLevel().registryAccess());
        PigmeeAccountSyncPacket.STREAM_CODEC.encode(buffer,packet);
        var decoded=PigmeeAccountSyncPacket.STREAM_CODEC.decode(buffer); buffer.release();
        h.assertTrue(decoded.sameValues(packet),"Network must preserve unlimited counts");
        h.assertTrue(bank.extract(64).getCount()==64,"Huge balance must remain withdrawable");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void legacyDepositsAndStagedInputMigrateWithoutLoss(GameTestHelper h) {
        var bank=bank(h); var tag=new CompoundTag();
        tag.put("StoredType",new ItemStack(Items.DIAMOND).save(h.getLevel().registryAccess()));
        tag.put("Input",new ItemStack(Items.DIAMOND,7).save(h.getLevel().registryAccess()));
        var entries=new ListTag(); var entry=new CompoundTag();
        entry.putInt("Count",100);entry.putLong("DepositedAt",h.getLevel().getGameTime());entry.putLong("TimeScaleTicks",24000);
        entries.add(entry);tag.put("Deposits",entries);tag.putInt("Payout",0);
        bank.loadWithComponents(tag,h.getLevel().registryAccess());
        h.assertTrue(bank.available().intValueExact()==50 && bank.extract(64).getCount()==7,"Staged input must return without a fee");
        h.assertTrue(bank.principalUnits().equals(units(100)),"Returning legacy input must not debit saved principal");
        var stagedOnly = new CompoundTag();
        stagedOnly.put("Input",new ItemStack(Items.DIAMOND,7).save(h.getLevel().registryAccess()));
        bank.loadWithComponents(stagedOnly,h.getLevel().registryAccess());
        var creative = player(h); creative.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        bank.getBlockState().getBlock().playerWillDestroy(h.getLevel(),bank.getBlockPos(),bank.getBlockState(),creative);
        h.getLevel().setBlockAndUpdate(bank.getBlockPos(),Blocks.AIR.defaultBlockState());
        var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(bank.getBlockPos()).inflate(1));
        h.assertTrue(drops.size()==1 && drops.getFirst().getItem().get(DataComponents.BLOCK_ENTITY_DATA)
                .copyTag().getCompound("Input").getInt("count")==7,
                "Creative breaking must also preserve a legacy staging slot without principal");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void detachedLegacyAccountSurvivesSaveBeforeMigration(GameTestHelper h) {
        var bank = bank(h);
        var registries = h.getLevel().registryAccess();
        var old = new CompoundTag();
        old.put("StoredType", new ItemStack(Items.DIAMOND).save(registries));
        var entry = new CompoundTag();
        entry.putInt("Count", 100);
        entry.putLong("DepositedAt", h.getLevel().getGameTime());
        entry.putLong("TimeScaleTicks", 24000);
        var entries = new ListTag();
        entries.add(entry);
        old.put("Deposits", entries);
        old.putInt("Payout", 5);
        var detached = new PigmeeBankBlockEntity(bank.getBlockPos(), bank.getBlockState());
        detached.loadWithComponents(old, registries);
        var saved = detached.saveWithoutMetadata(registries);
        h.assertTrue(saved.contains("Deposits") && !saved.contains("Ledger"), "write only the pending format");
        // Older affected versions already wrote both formats. That shape must remain recoverable.
        saved.put("Ledger", bank.saveWithoutMetadata(registries).getCompound("Ledger"));
        bank.loadWithComponents(saved, registries);
        h.assertTrue(bank.principalUnits().equals(units(100)) && bank.available().intValueExact() == 55,
                "Saving before level attachment must preserve both pending deposits and settled payout");
        var migrated = bank.saveWithoutMetadata(registries);
        bank.loadWithComponents(migrated, registries);
        h.assertTrue(bank.extract(64).getCount() == 55 && !bank.hasFunds(), "Migrate and pay out exactly once");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void bankBreakAndActualPlacementPreserveSettledPayout(GameTestHelper h) {
        var bank=bank(h); deposit(h,bank,64); deposit(h,bank,36);
        h.getLevel().destroyBlock(bank.getBlockPos(),true);
        var entities=h.getLevel().getEntitiesOfClass(ItemEntity.class,new AABB(h.absolutePos(POS)).inflate(1));
        h.assertTrue(entities.size()==1 && entities.getFirst().getItem().is(PigmeeBlocks.PIGMEE_BANK.get().asItem()),
                "Break must drop one bank, not a storm of item entities");
        var player=player(h); var destination=h.absolutePos(new BlockPos(3,1,1));
        h.getLevel().setBlockAndUpdate(destination.below(),Blocks.STONE.defaultBlockState());
        player.setItemInHand(InteractionHand.MAIN_HAND,entities.getFirst().getItem().copy());
        var hit=new BlockHitResult(destination.below().getCenter(),Direction.UP,destination.below(),false);
        player.getMainHandItem().useOn(new UseOnContext(player,InteractionHand.MAIN_HAND,hit));
        h.assertTrue(h.getLevel().getBlockEntity(destination) instanceof PigmeeBankBlockEntity,"Dropped bank must place normally");
        var restored=(PigmeeBankBlockEntity)h.getLevel().getBlockEntity(destination);
        h.assertTrue(restored.available().intValueExact()==50 && restored.principalUnits().signum()==0,
                "Payout must survive placement and must not earn a second round of interest");
        h.assertTrue(restored.extract(50).getCount()==50 && restored.extract(50).isEmpty(),"Payout must be collectible once");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void fluidCapabilityCapacitySimulationAndTypeLock(GameTestHelper h) {
        var tank=tank(h);
        var capability=h.getLevel().getCapability(Capabilities.FluidHandler.BLOCK,tank.getBlockPos(),Direction.UP);
        h.assertTrue(capability==tank,"All-side fluid capability must expose the account");
        var before=tank.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(tank.fill(new FluidStack(Fluids.WATER,Integer.MAX_VALUE),FluidAction.SIMULATE)==8_192_000,"Capacity must be 8192 B");
        h.assertTrue(before.equals(tank.saveWithoutMetadata(h.getLevel().registryAccess())),"Simulation must not mutate the account");
        h.assertTrue(tank.fill(new FluidStack(Fluids.WATER,Integer.MAX_VALUE),FluidAction.EXECUTE)==8_192_000,"Fill must stop at capacity");
        h.assertTrue(tank.getFluidInTank(0).getAmount()==4_096_000,"Immediate return must be 50%");
        h.assertTrue(tank.fill(new FluidStack(Fluids.LAVA,1000),FluidAction.EXECUTE)==0,"Cannot mix fluids");
        h.assertTrue(tank.fill(new FluidStack(Fluids.WATER,1),FluidAction.EXECUTE)==0,"Cannot exceed capacity");
        before=tank.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(tank.drain(1000,FluidAction.SIMULATE).getAmount()==1000,"Simulated drain must report available volume");
        h.assertTrue(before.equals(tank.saveWithoutMetadata(h.getLevel().registryAccess())),"Simulated drain must not charge principal");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void fluidPartialDrainKeepsRateAndFreesProportionalSpace(GameTestHelper h) {
        var tank=tank(h);tank.fill(new FluidStack(Fluids.WATER,100_000),FluidAction.EXECUTE);
        h.assertTrue(tank.drain(25_000,FluidAction.EXECUTE).getAmount()==25_000,"Drain 25 B");
        h.assertTrue(tank.principalUnits().equals(units(50_000)) && tank.returnRate()==500_000,"Leave 50 B principal at 50%");
        var saved=tank.saveWithoutMetadata(h.getLevel().registryAccess());
        tank.loadWithComponents(saved,h.getLevel().registryAccess());
        h.assertTrue(tank.available().intValueExact()==25_000,"Reload must preserve proportional accounting");
        tank.drain(25_000,FluidAction.EXECUTE);
        h.assertTrue(tank.fill(new FluidStack(Fluids.LAVA,1000),FluidAction.EXECUTE)==1000,"Empty tank may change type");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void bucketTransfersNeverDuplicateOrVoidContainers(GameTestHelper h) {
        var tank=tank(h);var player=player(h);
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WATER_BUCKET));
        h.assertTrue(FluidUtil.interactWithFluidHandler(player,InteractionHand.MAIN_HAND,tank),"Full bucket must deposit");
        h.assertTrue(player.getMainHandItem().is(Items.BUCKET) && tank.available().intValueExact()==500,"Bucket returns empty and fee applies");
        h.assertTrue(!FluidUtil.interactWithFluidHandler(player,InteractionHand.MAIN_HAND,tank),"A bucket cannot take only 500 mB");
        tank.fill(new FluidStack(Fluids.WATER,1000),FluidAction.EXECUTE);
        h.assertTrue(FluidUtil.interactWithFluidHandler(player,InteractionHand.MAIN_HAND,tank),"Two deposited buckets fund one withdrawal bucket");
        h.assertTrue(player.getMainHandItem().is(Items.WATER_BUCKET) && !tank.hasFunds(),"Withdrawal must debit exactly once");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void tankRecipeUsesBankAndSkyStoneTankAndProtectsStoredPayouts(GameTestHelper h) {
        var recipe=h.getLevel().getRecipeManager().byKey(PigmeeCraft.id("pigmee_tank")).orElseThrow().value();
        var crafting=(net.minecraft.world.item.crafting.CraftingRecipe)recipe;
        var sky = com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()
                ? new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("ae2", "sky_stone_tank")))
                : new ItemStack(Items.CAULDRON);
        var input=CraftingInput.of(2,1,List.of(new ItemStack(PigmeeBlocks.PIGMEE_BANK.get()),sky));
        h.assertTrue(crafting.matches(input,h.getLevel()) && crafting.assemble(input,h.getLevel().registryAccess()).is(PigmeeBlocks.PIGMEE_TANK.get().asItem()),"Requested recipe must craft");
        var bank=bank(h);deposit(h,bank,64);
        var filled=CraftingInput.of(2,1,List.of(bank.settledDrop(),sky));
        h.assertTrue(!crafting.matches(filled,h.getLevel()),"Crafting must not consume bank payouts");
        h.succeed();
    }
    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void remoteAndRemovedMenusCannotModifyAccounts(GameTestHelper h) {
        var bank=bank(h);var player=player(h);deposit(h,bank,64);
        var menu=new PigmeeBankMenu(1,player.getInventory(),bank);
        player.setPos(player.getX()+100,player.getY(),player.getZ());menu.clicked(0,0,ClickType.QUICK_MOVE,player);
        h.assertTrue(bank.available().intValueExact()==32,"Remote withdrawal must fail");
        h.getLevel().setBlockAndUpdate(bank.getBlockPos(),Blocks.AIR.defaultBlockState());
        h.assertTrue(!menu.stillValid(player),"Removed account must invalidate menus");
        h.succeed();
    }
    private static PigmeeBankBlockEntity bank(GameTestHelper h){h.setBlock(POS,PigmeeBlocks.PIGMEE_BANK.get());return (PigmeeBankBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(POS));}
    private static PigmeeTankBlockEntity tank(GameTestHelper h){h.setBlock(POS,PigmeeBlocks.PIGMEE_TANK.get());return (PigmeeTankBlockEntity)h.getLevel().getBlockEntity(h.absolutePos(POS));}
    private static void deposit(GameTestHelper h,PigmeeBankBlockEntity bank,int count){h.assertTrue(bank.deposit(new ItemStack(Items.DIAMOND,count)),"Deposit fixture failed");}
    private static FakePlayer player(GameTestHelper h){var p=new FakePlayer(h.getLevel(),new GameProfile(UUID.randomUUID(),"BankTest"));var pos=h.absolutePos(POS);p.setPos(pos.getX(),pos.getY(),pos.getZ());return p;}
}
