package com.moakiee.pigmeecraft.debug;

import appeng.api.stacks.AEItemKey;
import appeng.core.definitions.AEItems;
import appeng.me.cells.BasicCellInventory;
import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Items;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PigmeeCraft.MODID)
@PrefixGameTestTemplate(false)
public final class PigmeeDataPackGameTests {
    @GameTest(template = "pigmee_station_empty")
    public static void bigMentalmathRegistrationFollowsStandaloneLtApi(GameTestHelper helper) {
        var id = PigmeeCraft.id("big_pigmee_mentalmath_unit");
        boolean supported = com.moakiee.pigmeecraft.integration.PigmeeCompat.hasExactCpu();
        helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(id) == supported
                && BuiltInRegistries.ITEM.containsKey(id) == supported
                && BuiltInRegistries.BLOCK_ENTITY_TYPE.containsKey(id) == supported
                && BuiltInRegistries.MENU.containsKey(id) == supported, "BI registrations follow the standalone CPU API");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void pigBeeRecipesLoadOnlyWithProductiveBees(GameTestHelper helper) {
        var recipes = helper.getLevel().getRecipeManager();
        boolean loaded = ModList.get().isLoaded("productivebees");
        helper.assertTrue(recipes.byKey(PigmeeCraft.id("bee_produce/pig_bee")).isPresent() == loaded
                        && recipes.byKey(PigmeeCraft.id("centrifuge/honeycomb_pig_bee")).isPresent() == loaded,
                "Both Pig Bee recipes must follow Productive Bees availability");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void stonecuttingRecipesHaveValidOutputsAndUnlocks(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipes = level.getRecipeManager().getAllRecipesFor(RecipeType.STONECUTTING).stream()
                .filter(recipe -> recipe.getId().getNamespace().equals(PigmeeCraft.MODID)).toList();
        helper.assertTrue(recipes.size() == 98, "all 98 Pigmee stonecutting recipes load");
        for (var recipe : recipes) {
            var result = recipe.getResultItem(level.registryAccess());
            helper.assertTrue(!result.isEmpty() && BuiltInRegistries.ITEM.getKey(result.getItem())
                    .getNamespace().equals(PigmeeCraft.MODID), "valid output for " + recipe.getId());
        }
        var panelRecipe = PigmeeCraft.id("pink_pigmee_building_panel_stonecutting");
        var expectedPanel = PigmeeCraft.id("pink_pigmee_building_panel");
        helper.assertTrue(level.getRecipeManager().byKey(panelRecipe).orElseThrow()
                .getResultItem(level.registryAccess()).is(BuiltInRegistries.ITEM.get(expectedPanel)), "pink panel output");
        var unlock = PigmeeCraft.id("recipes/pigmee_building/" + panelRecipe.getPath());
        helper.assertTrue(level.getServer().getAdvancements().getAdvancement(unlock) != null, "tag-based panel unlock loads");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void rainbowPigmeeRecipeRequiresTheAnvilName(GameTestHelper helper) {
        var level = helper.getLevel();
        var recipe = (CraftingRecipe) level.getRecipeManager().byKey(PigmeeCraft.id("rainbow_pigmee_fumo"))
                .orElseThrow();
        var player = FakePlayerFactory.getMinecraft(level);
        CraftingContainer grid = new TransientCraftingContainer(player.inventoryMenu, 3, 3);
        var dyes = List.of(Items.RED_DYE, Items.ORANGE_DYE, Items.YELLOW_DYE, Items.GREEN_DYE,
                Items.CYAN_DYE, Items.BLUE_DYE, Items.PURPLE_DYE, Items.PINK_DYE);
        for (int i = 0; i < dyes.size(); i++) grid.setItem(i < 4 ? i : i + 1, new ItemStack(dyes.get(i)));
        var pigmee = new ItemStack(PigmeeFumos.PIGMEE_FUMO_ITEM.get());
        grid.setItem(4, pigmee);
        helper.assertTrue(!recipe.matches(grid, level), "unnamed Pigmee is rejected");
        pigmee.setHoverName(Component.literal("Jeb_"));
        helper.assertTrue(!recipe.matches(grid, level), "the name is case-sensitive");
        pigmee.setHoverName(Component.literal("jeb_"));
        pigmee.getOrCreateTag().putInt("RepairCost", 7);
        helper.assertTrue(recipe.matches(grid, level) && !recipe.isSpecial(), "anvil name matches with additional NBT");
        var result = recipe.assemble(grid, level.registryAccess());
        helper.assertTrue(result.is(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get()) && result.getCount() == 1
                && !result.hasCustomHoverName(), "one Rainbow Pigmee is crafted with its default name");
        grid.setItem(4, new ItemStack(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get()).setHoverName(Component.literal("jeb_")));
        helper.assertTrue(!recipe.matches(grid, level), "only the ordinary Pigmee can be used");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void namedFumosKeepTheirNameWhenBrokenAndReplaced(GameTestHelper helper) {
        var level = helper.getLevel();
        var origin = new BlockPos(1, 2, 1);
        var target = origin.east();
        var name = Component.literal("Named Pigmee");
        helper.setBlock(target.below(), Blocks.STONE);
        for (var entry : List.of(PigmeeFumos.PIGMEE_FUMO_ITEM, PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM)) {
            var item = entry.get();
            var block = item.getBlock();
            helper.setBlock(origin, block);
            var fumo = (FumoBlockEntity) helper.getBlockEntity(origin);
            fumo.setCustomName(name);
            var drops = Block.getDrops(fumo.getBlockState(), level, helper.absolutePos(origin), fumo);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(item) && drops.get(0).getHoverName().equals(name),
                    "Fumo drops itself with its name");
            var support = helper.absolutePos(target.below());
            var hit = new BlockHitResult(Vec3.atCenterOf(support), Direction.UP, support, false);
            var player = FakePlayerFactory.getMinecraft(level);
            helper.assertTrue(item.place(new BlockPlaceContext(level, player, InteractionHand.MAIN_HAND, drops.get(0), hit))
                    .consumesAction(), "dropped Fumo can be placed");
            var replaced = (FumoBlockEntity) helper.getBlockEntity(target);
            helper.assertTrue(name.equals(replaced.getCustomName()), "placed Fumo restores its name");
            helper.setBlock(target, Blocks.AIR);
        }
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void optionalBlockDropsFollowRegistration(GameTestHelper helper) {
        var level = helper.getLevel();
        var pos = new BlockPos(1, 2, 1);
        for (var path : List.of("pigmee_mentalmath_unit", "pigmee_molecular_assembler", "pigmee_pattern_provider",
                "pigmee_synthesis_station", "pigmee_running_wheel")) {
            var id = PigmeeCraft.id(path);
            var dependency = path.equals("pigmee_running_wheel") ? "create" : "ae2";
            if (ModList.get().isLoaded(dependency)) {
                helper.assertTrue(BuiltInRegistries.BLOCK.containsKey(id), "optional block is registered: " + id);
                var block = BuiltInRegistries.BLOCK.get(id);
                var drops = Block.getDrops(block.defaultBlockState(), level, helper.absolutePos(pos), null);
                helper.assertTrue(drops.size() == 1 && drops.get(0).is(block.asItem()), "block drops itself: " + id);
            } else {
                helper.assertTrue(!BuiltInRegistries.ITEM.containsKey(id), "optional item not registered: " + id);
            }
        }
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void optionalRecipeResultsKeepTheirNbt(GameTestHelper helper) {
        var level = helper.getLevel();
        var guide = level.getRecipeManager().byKey(PigmeeCraft.id("pigmee_guide"));
        helper.assertTrue(guide.isPresent() == ModList.get().isLoaded("guideme"), "guide recipe follows GuideME availability");
        guide.ifPresent(recipe -> {
            var result = recipe.getResultItem(level.registryAccess());
            helper.assertTrue(result.hasTag() && result.getTag().getString("guideId").equals("pigmeecraft:guide"),
                    "crafted guide opens the Pigmee guide");
        });
        var cell = level.getRecipeManager().byKey(PigmeeCraft.id("advanced_pigmee_storage_cell"));
        helper.assertTrue(cell.isPresent() == ModList.get().isLoaded("ae2"), "cell recipe follows AE2 availability");
        if (cell.isPresent()) {
            var result = cell.get().getResultItem(level.registryAccess());
            helper.assertTrue(Ae2Checks.carrotsInCell(result) == 8,
                    "crafted cell starts with eight carrots readable through AE2 storage");
        }
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void pigmeeCellsReturnTheirOwnIngredientsOnlyWhenEmpty(GameTestHelper helper) {
        if (ModList.get().isLoaded("ae2")) Ae2Checks.checkDisassembly(helper);
        helper.succeed();
    }

    private static final class Ae2Checks {
        private static void checkCapabilityLifecycle(GameTestHelper helper) {
            var position = new BlockPos(1, 2, 1);
            helper.setBlock(position, BuiltInRegistries.BLOCK.get(PigmeeCraft.id("pigmee_molecular_assembler")));
            assertCapabilityLifecycle(helper, helper.getBlockEntity(position), List.of(ForgeCapabilities.ITEM_HANDLER,
                    appeng.capabilities.Capabilities.CRAFTING_MACHINE,
                    appeng.capabilities.Capabilities.IN_WORLD_GRID_NODE_HOST));
            helper.setBlock(position, BuiltInRegistries.BLOCK.get(PigmeeCraft.id("pigmee_pattern_provider")));
            assertCapabilityLifecycle(helper, helper.getBlockEntity(position),
                    List.of(appeng.capabilities.Capabilities.GENERIC_INTERNAL_INV,
                            appeng.capabilities.Capabilities.IN_WORLD_GRID_NODE_HOST));
            helper.setBlock(position, BuiltInRegistries.BLOCK.get(PigmeeCraft.id("pigmee_synthesis_station")));
            assertCapabilityLifecycle(helper, helper.getBlockEntity(position),
                    List.of(appeng.capabilities.Capabilities.STORAGE));
        }

        private static long carrotsInCell(ItemStack cell) {
            var inventory = BasicCellInventory.createInventory(cell, null);
            return inventory.getAvailableStacks().get(AEItemKey.of(Items.CARROT));
        }

        private static void checkDisassembly(GameTestHelper helper) {
            var level = helper.getLevel();
            var player = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "PigmeeCellQA"));
            player.setShiftKeyDown(true);
            var inventory = player.getInventory();
            var advanced = Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.get();
            var charged = level.getRecipeManager().byKey(PigmeeCraft.id("advanced_pigmee_storage_cell"))
                    .orElseThrow().getResultItem(level.registryAccess()).copy();
            inventory.setItem(inventory.selected, charged);
            advanced.use(level, player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.getMainHandItem() == charged && carrotsInCell(charged) == 8,
                    "nonempty cell and its contents cannot be disassembled");
            for (var cell : List.of(Ae2Items.PIGMEE_STORAGE_CELL.get(), advanced)) {
                inventory.clearContent();
                inventory.setItem(inventory.selected, new ItemStack(cell));
                cell.use(level, player, InteractionHand.MAIN_HAND);
                helper.assertTrue(inventory.countItem(cell) == 0, "empty cell was disassembled");
                helper.assertTrue(inventory.countItem(Ae2Items.PIGMEE_ITEM_CELL_HOUSING.get()) == 1
                        && inventory.countItem(Ae2Items.PIGMEE_STORAGE_COMPONENT.get()) == 1,
                        "cell returns one Pigmee housing and component");
                helper.assertTrue(inventory.countItem(AEItems.CELL_COMPONENT_256K.asItem()) == (cell == advanced ? 1 : 0),
                        "only the advanced cell returns a 256k component");
            }
        }
    }

    @GameTest(template = "pigmee_station_empty")
    public static void exposedCapabilitiesFollowBlockEntityLifecycle(GameTestHelper helper) {
        var position = new BlockPos(1, 2, 1);
        helper.setBlock(position, com.moakiee.pigmeecraft.registry.PigmeeBlocks.PIGMEE_TANK.get());
        assertCapabilityLifecycle(helper, helper.getBlockEntity(position), List.of(ForgeCapabilities.FLUID_HANDLER));
        if (ModList.get().isLoaded("ae2")) Ae2Checks.checkCapabilityLifecycle(helper);
        helper.succeed();
    }

    private static void assertCapabilityLifecycle(GameTestHelper helper, BlockEntity entity,
            List<Capability<?>> capabilities) {
        var handles = capabilities.stream().map(capability -> entity.getCapability(capability, Direction.NORTH)).toList();
        var invalidations = new AtomicInteger();
        for (var handle : handles) {
            helper.assertTrue(handle.isPresent(), "Capability is available before invalidation: " + entity.getType());
            handle.addListener(ignored -> invalidations.incrementAndGet());
        }
        entity.invalidateCaps();
        for (var handle : handles) {
            helper.assertTrue(!handle.isPresent(), "Old capability expires on invalidation: " + entity.getType());
        }
        helper.assertTrue(invalidations.get() == handles.size(), "Consumers receive capability invalidation");
        for (var capability : capabilities) {
            helper.assertTrue(!entity.getCapability(capability, Direction.SOUTH).isPresent(),
                    "Invalidated capability stays unavailable");
        }
        entity.reviveCaps();
        var revived = capabilities.stream().map(capability -> entity.getCapability(capability, Direction.SOUTH)).toList();
        for (var handle : revived) {
            helper.assertTrue(handle.isPresent(), "Capability is restored after revival");
        }
        helper.getLevel().removeBlock(entity.getBlockPos(), false);
        for (var handle : revived) {
            helper.assertTrue(!handle.isPresent(), "Restored capability expires when block entity is removed");
        }
    }
}
