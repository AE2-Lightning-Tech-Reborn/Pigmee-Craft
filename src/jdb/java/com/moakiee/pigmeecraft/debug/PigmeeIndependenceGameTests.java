package com.moakiee.pigmeecraft.debug;

import appeng.api.stacks.GenericStack;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import com.moakiee.pigmeecraft.gametest.TestStacks;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Items;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import appeng.api.config.Actionable;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.api.networking.crafting.CalculationStrategy;
import appeng.api.networking.crafting.ICraftingSimulationRequester;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.blockentity.crafting.CraftingBlockEntity;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import appeng.blockentity.storage.DriveBlockEntity;
import appeng.core.definitions.AEBlocks;
import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeePatternProviderBlockEntity;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.registry.*;
import com.mojang.authlib.GameProfile;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.gametest.*;

public final class PigmeeIndependenceGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 2);

    public static void optionalRegistrationsMatchInstalledMods(GameTestHelper h) {
        boolean lt = PigmeeCompat.hasLightningTech();
        for (String path : List.of("pigmee_crystal_catalyzer", "research_note", "charred_ritual_fragment")) {
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id(path)) == lt, "wrong optional registration: " + path);
        }
        h.assertTrue(BuiltInRegistries.ITEM.getValue(PigmeeCraft.id("pigmee_fumo")) == PigmeeFumos.PIGMEE_FUMO_ITEM.get(), "ordinary Pigmee must belong to this mod");
        h.assertTrue(BuiltInRegistries.ITEM.getKey(PigmeeFumos.PIGMEE_FUMO_ITEM.get()).equals(PigmeeCraft.id("pigmee_fumo")), "ordinary Pigmee canonical ID must migrate");
        if (!lt) h.assertTrue(!ModList.get().isLoaded("thunderbolt"), "standalone fixture must not contain Thunderbolt");
        var recipes = h.getLevel().recipeAccess();
        h.assertTrue(recipes.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("pigmee_fumo"))).isPresent(), "ordinary Pigmee recipe must load");
        h.assertTrue(recipes.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("pigmee_crystal_catalyzer"))).isPresent() == lt, "optional catalyst recipe must follow registration");
        h.succeed();
    }

    public static void oldOrdinaryDollAndSharedEntityIdPreserveData(GameTestHelper h) {
        var stack = PigmeeFumos.PIGMEE_FUMO_ITEM.toStack(7);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal("old pig"));
        var tag = TestStacks.save(h, stack);
        tag.putString("id", "ae2lt:pigmee_fumo");
        var migrated = TestStacks.load(h, tag);
        h.assertTrue(ItemStack.matches(migrated, stack), "ordinary item count/name must migrate");
        for (var block : List.of(PigmeeFumos.PIGMEE_FUMO.get(), PigmeeFumos.RAINBOW_PIGMEE_FUMO.get(), PigmeeFumos.FLYING_PIGMEE_FUMO.get())) {
            h.setBlock(POS, block.defaultBlockState());
            FumoBlockEntity doll = h.getBlockEntity(POS, FumoBlockEntity.class);
            doll.setCustomName(Component.literal("old placed pig")); doll.toggleSpinning();
            var saved = doll.saveWithFullMetadata(h.getLevel().registryAccess()); saved.putString("id", "ae2lt:fumo");
            var loaded = BlockEntity.loadStatic(doll.getBlockPos(), doll.getBlockState(), saved, h.getLevel().registryAccess());
            h.assertTrue(loaded instanceof FumoBlockEntity, "shared LT entity ID must migrate for Pigmee blocks");
            var copy = (FumoBlockEntity) loaded;
            h.assertTrue(copy.isSpinning() && copy.getCustomName().getString().equals("old placed pig"), "placed name/spin lost");
            h.assertTrue(saved.getStringOr("id", "").equals("ae2lt:fumo"), "migration must not mutate caller's original NBT");
        }
        h.succeed();
    }

    public static void firstJoinGiftBelongsToPigmeeAndKeepsOldReceipt(GameTestHelper h) {
        var player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(UUID.randomUUID(),"GiftTest"),ClientInformation.createDefault());
        com.moakiee.pigmeecraft.event.PigmeeFumoGiftHandler.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));
        h.assertTrue(player.getInventory().countItem(PigmeeFumos.PIGMEE_FUMO_ITEM.get())==1,"first join gives Pigmee-owned doll");
        com.moakiee.pigmeecraft.event.PigmeeFumoGiftHandler.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));
        h.assertTrue(player.getInventory().countItem(PigmeeFumos.PIGMEE_FUMO_ITEM.get())==1,"second join must not give twice");
        player.getInventory().clearContent();
        com.moakiee.pigmeecraft.event.PigmeeFumoGiftHandler.onPlayerLoggedIn(new PlayerEvent.PlayerLoggedInEvent(player));
        h.assertTrue(player.getInventory().isEmpty(),"old ae2lt receipt must prevent a replacement gift");
        h.succeed();
    }

    public static void fullInventoryGiftRespectsDropCapture(GameTestHelper h) {
        var player = new ServerPlayer(h.getLevel().getServer(), h.getLevel(),
                new GameProfile(UUID.randomUUID(), "FullGift"), ClientInformation.createDefault());
        var pos = h.absolutePos(POS);
        player.setPos(net.minecraft.world.phys.Vec3.atCenterOf(pos));
        for (int i = 0; i < player.getInventory().getNonEquipmentItems().size(); i++) {
            player.getInventory().setItem(i, new ItemStack(Items.STONE, 64));
        }
        var captured = new ArrayList<ItemEntity>();
        var previous = player.captureDrops(captured);
        try {
            var login = new PlayerEvent.PlayerLoggedInEvent(player);
            com.moakiee.pigmeecraft.event.PigmeeFumoGiftHandler.onPlayerLoggedIn(login);
            com.moakiee.pigmeecraft.event.PigmeeFumoGiftHandler.onPlayerLoggedIn(login);
            h.assertTrue(captured.size() == 1 && captured.getFirst().getItem().is(PigmeeFumos.PIGMEE_FUMO_ITEM),
                    "one gift goes to the drop capture owner");
            h.assertTrue(h.getLevel().getEntity(captured.getFirst().getUUID()) == null,
                    "captured gift must not also be added directly to the world");
        } finally {
            player.captureDrops(previous);
        }
        h.succeed();
    }

    public static final class Ae2 {
        public static void coreRejectsFormerModdedFoundations(GameTestHelper h) {
            var foundations = new ArrayList<net.minecraft.world.level.block.Block>();
            foundations.add(AEBlocks.FLUIX_BLOCK.block());
            if (PigmeeCompat.hasLightningTech())
                foundations.add(BuiltInRegistries.BLOCK.getValue(Identifier.parse("ae2lt:overload_crystal_block")));
            for (var foundation : foundations) {
                h.setBlock(POS.below(), foundation);
                var pig = h.spawn(EntityTypes.PIG,POS);
                pig.setPos(h.absolutePos(POS).getX()+0.5,h.absolutePos(POS).getY(),h.absolutePos(POS).getZ()+0.5);
                pig.hurt(new net.minecraft.world.damagesource.DamageSource(h.getLevel().registryAccess()
                        .lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                        .getOrThrow(net.minecraft.world.damagesource.DamageTypes.FALLING_ANVIL),pig),5);
                h.assertTrue(!pig.isRemoved() && pig.isAlive(),"modded foundation must not convert the pig: " + foundation);
                var bounds = new AABB(h.absolutePos(POS)).inflate(1);
                var drops = h.getLevel().getEntitiesOfClass(ItemEntity.class,bounds);
                h.assertTrue(drops.isEmpty(),"modded foundation must not drop a core: " + foundation);
                pig.discard();
            }
            h.succeed();
        }

        public static void blockedAutomaticOutputWaitsForOriginalSideAfterReload(GameTestHelper h) {
            var registries = h.getLevel().registryAccess();
            h.setBlock(POS, Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get());
            h.setBlock(POS.above(), AEBlocks.CREATIVE_ENERGY_CELL.block());
            h.setBlock(POS.below(), net.minecraft.world.level.block.Blocks.BARREL);
            com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity machine = h.getBlockEntity(POS, com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity.class);
            var raw = h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Identifier.withDefaultNamespace("oak_planks"))).orElseThrow();
            var inputs = new ItemStack[9];
            Arrays.fill(inputs, ItemStack.EMPTY);
            inputs[0] = new ItemStack(Items.OAK_LOG);
            var pattern = PatternDetailsHelper.encodeCraftingPattern(new RecipeHolder<>(raw.id(), (CraftingRecipe) raw.value()),
                    inputs, new ItemStack(Items.OAK_PLANKS, 4), false, false);
            h.runAfterDelay(40, () -> {
                var supplied = new appeng.api.stacks.KeyCounter();
                supplied.add(AEItemKey.of(Items.OAK_LOG), 1);
                h.assertTrue(machine.pushPattern(PatternDetailsHelper.decodePattern(pattern, h.getLevel()),
                        new appeng.api.stacks.KeyCounter[]{supplied}, net.minecraft.core.Direction.EAST), "job accepted");
                h.startSequence().thenWaitUntil(() -> h.assertTrue(machine.getInternalInventory().getStackInSlot(9).getCount() == 4,
                        "output waits for the eastern destination")).thenExecute(() -> {
                    var saved = machine.saveWithoutMetadata(registries);
                    machine.loadWithComponents(com.moakiee.pigmeecraft.util.PigmeeValueIo.input(saved, registries));
                }).thenIdle(5).thenExecute(() -> {
                    net.minecraft.world.level.block.entity.BarrelBlockEntity wrong = h.getBlockEntity(POS.below(), net.minecraft.world.level.block.entity.BarrelBlockEntity.class);
                    h.assertTrue(wrong.isEmpty() && machine.getInternalInventory().getStackInSlot(9).getCount() == 4,
                            "reload or retry must not redirect an automatic result to another side");
                    h.setBlock(POS.east(), net.minecraft.world.level.block.Blocks.BARREL);
                }).thenWaitUntil(() -> {
                    net.minecraft.world.level.block.entity.BarrelBlockEntity target = h.getBlockEntity(POS.east(), net.minecraft.world.level.block.entity.BarrelBlockEntity.class);
                    h.assertTrue(target.countItem(Items.OAK_PLANKS) == 4 && machine.getInternalInventory().getStackInSlot(9).isEmpty(),
                            "all four planks delivered exactly once to original side");
                }).thenSucceed();
            });
        }

        public static void mentalmathCraftsThroughSelectedCpuBackend(GameTestHelper h) {
            var cpuPos = new BlockPos(1,2,2); var providerPos = new BlockPos(2,2,2);
            h.setBlock(new BlockPos(0,2,2),AEBlocks.CREATIVE_ENERGY_CELL.block());
            h.setBlock(cpuPos,Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get());
            h.setBlock(providerPos,Ae2Blocks.PIGMEE_PATTERN_PROVIDER.get());
            h.setBlock(new BlockPos(3,2,2),Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get());
            h.setBlock(new BlockPos(2,2,1),AEBlocks.DRIVE.block());
            DriveBlockEntity drive = h.getBlockEntity(new BlockPos(2,2,1), DriveBlockEntity.class);
            drive.getInternalInventory().setItemDirect(0,Ae2Items.PIGMEE_STORAGE_CELL.toStack());
            PigmeePatternProviderBlockEntity provider = h.getBlockEntity(providerPos, PigmeePatternProviderBlockEntity.class);
            var raw = h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Identifier.withDefaultNamespace("oak_planks"))).orElseThrow();
            var recipe = new RecipeHolder<CraftingRecipe>(raw.id(),(CraftingRecipe)raw.value());
            var inputs = new ItemStack[9]; Arrays.fill(inputs,ItemStack.EMPTY); inputs[0]=new ItemStack(Items.OAK_LOG);
            provider.getPatternInventory().setItemDirect(0,PatternDetailsHelper.encodeCraftingPattern(recipe,inputs,new ItemStack(Items.OAK_PLANKS,4),false,false));
            h.runAfterDelay(40,()->{
                AENetworkedBlockEntity cpu = h.getBlockEntity(cpuPos, AENetworkedBlockEntity.class);
                h.assertTrue((cpu.getClass()==CraftingBlockEntity.class) != PigmeeCompat.hasLightningTech(),"wrong CPU backend selected");
                var grid = provider.getMainNode().getGrid();
                h.assertTrue(grid!=null && provider.getMainNode().isActive(),"fixture grid active");
                var service = grid.getCraftingService();
                h.assertTrue(service.getCpus().stream().anyMatch(c -> c.getAvailableStorage()==256),"256-byte Pigmee CPU must be discovered");
                var source = IActionSource.ofMachine(provider);
                var storage = grid.getStorageService().getInventory();
                h.assertTrue(storage.insert(AEItemKey.of(Items.OAK_LOG),1,Actionable.MODULATE,source)==1,"fixture log stored");
                var requester = new ICraftingSimulationRequester() {
                    public IActionSource getActionSource() {return source;}
                    public appeng.api.networking.IGridNode getGridNode(){return provider.getMainNode().getNode();}
                };
                var future = service.beginCraftingCalculation(h.getLevel(),requester,AEItemKey.of(Items.OAK_PLANKS),4,CalculationStrategy.REPORT_MISSING_ITEMS);
                boolean[] submitted={false};
                h.succeedWhen(()->{
                    h.assertTrue(future.isDone(),"planning completes");
                    if(!submitted[0]) try {
                        var plan=future.get(); h.assertTrue(!plan.simulation(),"one log is sufficient");
                        var result=service.submitJob(plan,null,null,true,source);
                        h.assertTrue(result.successful(),"CPU accepts plan: "+result.errorCode());submitted[0]=true;
                    } catch(Exception e){throw new RuntimeException(e);}
                    h.assertTrue(storage.extract(AEItemKey.of(Items.OAK_PLANKS),4,Actionable.SIMULATE,source)==4,"all four crafted planks returned to ME storage");
                    h.assertTrue(storage.extract(AEItemKey.of(Items.OAK_LOG),1,Actionable.SIMULATE,source)==0,"one log consumed exactly");
                });
            });
        }

        private static final class GridProbe implements IMolecularAssemblerSupportedPattern {
            private final AEItemKey log = AEItemKey.of(Items.OAK_LOG);
            private final IllegalStateException failure = new IllegalStateException("interrupted grid fill");
            private boolean interrupt;
            private boolean failCheck;
            private int checks;

            @Override public AEItemKey getDefinition() { return log; }
            @Override public IInput[] getInputs() { return new IInput[0]; }
            @Override public List<GenericStack> getOutputs() { return List.of(new GenericStack(log, 1)); }
            @Override public boolean isItemValid(int slot, AEItemKey key, Level level) { return log.equals(key); }
            @Override public boolean isSlotEnabled(int slot) { return slot < 2; }

            @Override
            public void fillCraftingGrid(KeyCounter[] inputs, CraftingGridAccessor grid) {
                for (int i = 0; i < 2; i++) {
                    grid.set(i, log.toStack());
                    inputs[0].remove(log, 1);
                    if (interrupt) throw failure;
                }
            }

            @Override
            public ItemStack assemble(CraftingInput input, Level level) {
                checks++;
                if (failCheck) throw failure;
                return input.ingredientCount() == 2 ? log.toStack() : ItemStack.EMPTY;
            }
        }
        public static void interruptedFillCanBeRetriedOnSameAssembler(GameTestHelper h) {
            h.setBlock(POS, Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get());
            PigmeeMolecularAssemblerBlockEntity machine = h.getBlockEntity(POS, PigmeeMolecularAssemblerBlockEntity.class);
            var pattern = new GridProbe();
            var input = new KeyCounter();
            input.add(pattern.log, 2);
            var inputs = new KeyCounter[]{input};
            pattern.interrupt = true;
            try {
                machine.pushPattern(pattern, inputs, Direction.WEST);
                h.fail("Expected the adapter exception");
            } catch (IllegalStateException ex) {
                h.assertTrue(ex == pattern.failure, "Preserve the original adapter exception");
            }
            h.assertTrue(machine.getCurrentPattern() == null && machine.getInternalInventory().isEmpty(),
                    "No partial grid or automatic job after an exception");
            h.assertTrue(input.get(pattern.log) == 2, "Return all borrowed inputs to their original counter");
            pattern.interrupt = false;
            pattern.failCheck = true;
            try {
                machine.pushPattern(pattern, inputs, Direction.SOUTH);
                h.fail("Expected the recipe check exception");
            } catch (IllegalStateException ex) {
                h.assertTrue(ex == pattern.failure, "Preserve the original recipe exception");
            }
            h.assertTrue(input.get(pattern.log) == 2 && machine.getCurrentPattern() == null
                    && machine.getInternalInventory().isEmpty(), "A failed final check is also reversible");
            pattern.failCheck = false;
            h.assertTrue(machine.pushPattern(pattern, inputs, Direction.EAST) && input.isEmpty(),
                    "Retry consumes the original inputs exactly once");
            h.succeed();
        }
        public static void rejectedFillRestoresAllInputVariants(GameTestHelper h) {
            h.setBlock(POS, Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get());
            PigmeeMolecularAssemblerBlockEntity machine = h.getBlockEntity(POS, PigmeeMolecularAssemblerBlockEntity.class);
            var pattern = new GridProbe();
            var input = new KeyCounter();
            var other = AEItemKey.of(Items.OAK_PLANKS);
            input.add(pattern.log, 2);
            input.add(other, 3);
            try {
                machine.pushPattern(pattern, new KeyCounter[]{input}, Direction.NORTH);
                h.fail("A leftover input must fail admission");
            } catch (IllegalStateException expected) {
                h.assertTrue(input.get(pattern.log) == 2 && input.get(other) == 3,
                        "Do not consume only the variants that fit");
            }
            h.assertTrue(machine.getCurrentPattern() == null && machine.getInternalInventory().isEmpty(),
                    "Rejected job must leave the entire machine empty");
            h.assertTrue(pattern.checks == 0, "Never assemble a rejected job");
            h.succeed();
        }
        public static void automaticFillChecksOnlyTheCompleteGrid(GameTestHelper h) {
            h.setBlock(POS, Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get());
            PigmeeMolecularAssemblerBlockEntity machine = h.getBlockEntity(POS, PigmeeMolecularAssemblerBlockEntity.class);
            var pattern = new GridProbe();
            var input = new KeyCounter();
            input.add(pattern.log, 2);
            h.assertTrue(machine.pushPattern(pattern, new KeyCounter[]{input}, Direction.NORTH), "Job accepted");
            h.assertTrue(pattern.checks == 1, "Only one check after both slots are ready, got " + pattern.checks);
            h.succeed();
        }
    }
}
