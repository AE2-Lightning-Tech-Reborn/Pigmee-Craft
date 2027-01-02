package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.client.ctm.ConnectionPredicates;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.phys.AABB;

public final class PigmeeOptionalAe2GameTests {
    public static void advancedCellStartsWithEightCarrots(GameTestHelper h) {
        if (!PigmeeCompat.hasAe2()) { h.succeed(); return; }
        var input = CraftingInput.of(3, 1, List.of(
                new ItemStack(BuiltInRegistries.ITEM.getValue(PigmeeCraft.id("pigmee_item_cell_housing"))),
                new ItemStack(BuiltInRegistries.ITEM.getValue(PigmeeCraft.id("pigmee_storage_component"))),
                new ItemStack(BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.parse("ae2:cell_component_256k")))));
        var recipe = h.getLevel().recipeAccess().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, input, h.getLevel()).orElseThrow();
        var result = recipe.value().assemble(input);
        var contents = result.get(appeng.api.ids.AEComponents.STORAGE_CELL_INV);
        h.assertTrue(result.is(BuiltInRegistries.ITEM.getValue(PigmeeCraft.id("advanced_pigmee_storage_cell")))
                && contents != null && contents.size() == 1 && contents.getFirst().amount() == 8
                && contents.getFirst().what() instanceof appeng.api.stacks.AEItemKey key && key.getItem() == Items.CARROT,
                "Crafting must seed eight carrots after registry components are bound");
        h.succeed();
    }

    public static void connectedTexturesRespectBlockIdentityAndSlabHeight(GameTestHelper h) {
        var pos = new BlockPos(2, 2, 2);
        var absolute = h.absolutePos(pos);
        var level = h.getLevel();
        var panel = PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(net.minecraft.world.item.DyeColor.PINK).get();
        for (var direction : Direction.values()) {
            var neighbour = pos.relative(direction);
            h.setBlock(neighbour, panel);
            h.assertTrue(ConnectionPredicates.SAME_BLOCK.connects(level, absolute, panel.defaultBlockState(), direction),
                    "matching panels must connect on every face");
            h.setBlock(neighbour, Blocks.STONE);
            h.assertTrue(!ConnectionPredicates.SAME_BLOCK.connects(level, absolute, panel.defaultBlockState(), direction),
                    "unrelated blocks must keep their border");
        }
        var slab = PigmeeBlocks.PIGMEE_BUILDING_SLAB.get();
        for (var type : SlabType.values()) {
            var state = slab.defaultBlockState().setValue(SlabBlock.TYPE, type);
            for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                if (x == 0 && y == 0 && z == 0) continue;
                var neighbour = pos.offset(x, y, z);
                h.setBlock(neighbour, state);
                h.assertTrue(ConnectionPredicates.SAME_SLAB.connects(level, absolute, state, h.absolutePos(neighbour))
                                == (type == SlabType.DOUBLE || y == 0),
                        "slab edges and diagonals must connect only at compatible heights");
            }
            var otherType = type == SlabType.TOP ? SlabType.BOTTOM : SlabType.TOP;
            h.setBlock(pos.north(), state.setValue(SlabBlock.TYPE, otherType));
            h.assertTrue(!ConnectionPredicates.SAME_SLAB.connects(level, absolute, state, Direction.NORTH),
                    "different slab types must keep their border");
            h.setBlock(pos.north(), panel);
            h.assertTrue(!ConnectionPredicates.SAME_SLAB.connects(level, absolute, state, Direction.NORTH),
                    "a non-slab neighbour must not be queried for a slab property");
        }
        h.succeed();
    }

    public static void creativeDollCopiesWithoutLtAndConvertsWithLt(GameTestHelper h) {
        if (!PigmeeCompat.hasLightningTech()) {
            var tooltip = PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.toStack()
                    .getTooltipLines(Item.TooltipContext.of(h.getLevel()), null, TooltipFlag.NORMAL);
            h.assertTrue(tooltip.stream().noneMatch(line -> line.toString().contains("creative_pigmee_fumo.perch")),
                    "no CPU hint without LT");
        }
        var recipe = new com.moakiee.pigmeecraft.recipe.CreativePigmeeDuplicationRecipe();
        var named = new ItemStack(Items.DIAMOND); named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("named"));
        var input = CraftingInput.of(2,1,List.of(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.toStack(), named));
        var result = recipe.assemble(input);
        h.assertTrue(result.getCount()==64 && ItemStack.isSameItemSameComponents(result,named), "copy must preserve components");
        h.assertTrue(recipe.getRemainingItems(input).get(0).is(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get()), "creative catalyst must remain");
        var lightningRod = Items.LIGHTNING_ROD.weathering().unaffected();
        var rod = CraftingInput.of(2, 1, List.of(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.toStack(), new ItemStack(lightningRod)));
        var converted = recipe.assemble(rod);
        h.assertTrue(PigmeeCompat.hasLightningTech() ? !converted.is(lightningRod) && !converted.isEmpty()
                : converted.is(lightningRod) && converted.getCount()==64, "LT-only conversion boundary violated");
        h.succeed();
    }

    public static void catalystRecipesRejectExtraSlotsAndPreserveInputData(GameTestHelper h) {
        for (String path : List.of("creative_pigmee_duplication", "rainbow_pigmee_color_cycle",
                "hyperdimensional_pigmee_conversion")) {
            boolean conversion = path.equals("hyperdimensional_pigmee_conversion");
            if (conversion && !PigmeeCompat.hasLightningTech()) continue;
            var recipe = (net.minecraft.world.item.crafting.CraftingRecipe) h.getLevel().recipeAccess()
                    .byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id(path))).orElseThrow().value();
            var catalyst = switch (path) {
                case "creative_pigmee_duplication" -> PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.toStack(3);
                case "rainbow_pigmee_color_cycle" -> PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.toStack(3);
                default -> PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.toStack(3);
            };
            var target = new ItemStack(conversion ? Items.LIGHTNING_ROD.weathering().unaffected()
                    : path.equals("creative_pigmee_duplication") ? Items.DIAMOND_SWORD : Items.WOOL.white());
            catalyst.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Keep catalyst data"));
            target.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME,
                    net.minecraft.network.chat.Component.literal("Keep target data"));
            var originalCatalyst = catalyst.copy();
            var originalTarget = target.copy();
            var slots = net.minecraft.core.NonNullList.withSize(9, ItemStack.EMPTY);
            slots.set(0, catalyst);
            slots.set(8, target);
            var input = CraftingInput.of(3, 3, slots);
            h.assertTrue(recipe.matches(input, h.getLevel()), "Valid scattered input rejected: " + path);
            var result = recipe.assemble(input);
            if (conversion) {
                h.assertTrue(!result.isEmpty() && !result.is(Items.LIGHTNING_ROD.weathering().unaffected()), "Conversion failed");
                var unsupported = CraftingInput.of(2, 1, List.of(catalyst, new ItemStack(Items.DIAMOND)));
                h.assertTrue(!recipe.matches(unsupported, h.getLevel())
                        && recipe.assemble(unsupported).isEmpty(),
                        "Hyperdimensional recipe must not duplicate arbitrary items");
            } else {
                var expected = path.equals("creative_pigmee_duplication")
                        ? target.copyWithCount(64) : target.transmuteCopy(Items.WOOL.orange(), 1);
                h.assertTrue(ItemStack.matches(result, expected), "Wrong output or lost target data: " + path);
            }
            var remaining = recipe.getRemainingItems(input);
            h.assertTrue(remaining.stream().filter(stack -> !stack.isEmpty()).count() == 1,
                    "Only one catalyst may remain: " + path);
            var expectedCatalyst = conversion ? PigmeeFumos.PIGMEE_FUMO_ITEM.toStack() : catalyst.copyWithCount(1);
            h.assertTrue(ItemStack.matches(remaining.get(0), expectedCatalyst), "Wrong catalyst return: " + path);
            for (var invalidSlots : List.of(List.of(target), List.of(catalyst), List.of(catalyst, catalyst),
                    List.of(catalyst, catalyst, target), List.of(catalyst, target, target),
                    List.of(ItemStack.EMPTY))) {
                var invalid = CraftingInput.of(invalidSlots.size(), 1, invalidSlots);
                h.assertTrue(!recipe.matches(invalid, h.getLevel())
                        && recipe.assemble(invalid).isEmpty(),
                        "Invalid occupied slots accepted: " + path);
            }
            h.assertTrue(ItemStack.matches(catalyst, originalCatalyst) && ItemStack.matches(target, originalTarget),
                    "Recipe mutated its inputs: " + path);
        }
        h.succeed();
    }

    public static void hyperdimensionalDollWorksWithoutLightningTech(GameTestHelper h) {
        var block = PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get();
        var item = PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get();
        h.assertTrue(BuiltInRegistries.ITEM.getValue(PigmeeCraft.id("hyperdimensional_pigmee_fumo")) == item,
                "Hyperdimensional Pigmee must always be registered");
        BlockPos pos = new BlockPos(2, 2, 2);
        h.setBlock(pos, block.defaultBlockState());
        com.moakiee.pigmeecraft.blockentity.FumoBlockEntity doll = h.getBlockEntity(pos, com.moakiee.pigmeecraft.blockentity.FumoBlockEntity.class);
        doll.setCustomName(net.minecraft.network.chat.Component.literal("independent doll"));
        doll.toggleSpinning();
        var saved = doll.saveWithFullMetadata(h.getLevel().registryAccess());
        var loaded = net.minecraft.world.level.block.entity.BlockEntity.loadStatic(
                doll.getBlockPos(), doll.getBlockState(), saved, h.getLevel().registryAccess());
        h.assertTrue(loaded instanceof com.moakiee.pigmeecraft.blockentity.FumoBlockEntity restored
                        && restored.isSpinning() && doll.getCustomName().equals(restored.getCustomName()),
                "Hyperdimensional doll must retain its block entity and data without LT");
        var stack = new ItemStack(item);
        h.assertTrue(com.moakiee.pigmeecraft.item.PigmeeEquipment.isPigmee(stack),
                "Hyperdimensional Pigmee must be recognized as wearable without LT");
        var drops = net.minecraft.world.level.block.Block.getDrops(block.defaultBlockState(),
                h.getLevel(), h.absolutePos(pos), doll);
        h.assertTrue(drops.stream().anyMatch(drop -> drop.is(item)),
                "Hyperdimensional doll must drop its item without LT");
        h.assertTrue(h.getLevel().recipeAccess()
                        .byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("hyperdimensional_pigmee_conversion"))).isPresent()
                        == PigmeeCompat.hasLightningTech(),
                "Hyperdimensional conversion must still require LT");
        h.assertTrue(BuiltInRegistries.ENTITY_TYPE.containsKey(PigmeeCraft.id("ritual_hyperdimensional_pigmee"))
                        == PigmeeCompat.hasLightningTech(),
                "The research ritual must still require LT");
        h.succeed();
    }

    public static void pigmeeTooltipsStayFixedAndLightningMixinFollowsLightningTech(GameTestHelper h) {
        boolean lt = PigmeeCompat.hasLightningTech();
        var plugin = new com.moakiee.pigmeecraft.mixin.PigmeeMixinPlugin();
        h.assertTrue(plugin.shouldApplyMixin("net.minecraft.client.renderer.entity.LightningBoltRenderer",
                "com.moakiee.pigmeecraft.mixin.lt.LightningBoltRendererMixin") == lt,
                "Lightning render integration must be disabled without LT");
        var items = new java.util.ArrayList<net.minecraft.world.item.Item>(List.of(
                PigmeeFumos.PIGMEE_FUMO_ITEM.get(), PigmeeFumos.HAKIMI_FUMO_ITEM.get(),
                PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get(), PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get(),
                PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get()));
        items.add(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get());
        if (PigmeeCompat.hasAe2()) items.add(BuiltInRegistries.ITEM.getValue(PigmeeCraft.id("pigmee_mentalmath_unit")));
        for (var item : items) {
            var stack = new ItemStack(item);
            var keys = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(h.getLevel()),
                    null, net.minecraft.world.item.TooltipFlag.NORMAL).stream()
                    .map(net.minecraft.network.chat.Component::getContents)
                    .filter(net.minecraft.network.chat.contents.TranslatableContents.class::isInstance)
                    .map(net.minecraft.network.chat.contents.TranslatableContents.class::cast)
                    .map(net.minecraft.network.chat.contents.TranslatableContents::getKey)
                    .filter(key -> key.startsWith("tooltip.pigmeecraft."))
                    .toList();
            String path = BuiltInRegistries.ITEM.getKey(item).getPath();
            int lines = path.equals("pigmee_mentalmath_unit") ? 2 : 4;
            String prefix = "tooltip.pigmeecraft." + path + ".";
            var expected = new java.util.ArrayList<String>();
            for (int line = 1; line <= lines; line++) expected.add(prefix + line);
            if (item == PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get() && PigmeeCompat.hasCreativePigmeeCrafting()) {
                expected.add(prefix + "perch");
                expected.add(prefix + "dream");
            }
            h.assertTrue(keys.equals(expected), "Unexpected Pigmee tooltip for " + path + ": " + keys);
        }
        h.succeed();
    }

    public static void registrationsAndRecipesMatchInstalledIntegrations(GameTestHelper h) {
        boolean ae = PigmeeCompat.hasAe2();
        h.assertTrue(BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id("big_pigmee_mentalmath_unit"))
                == PigmeeCompat.hasExactCpu(), "BI unit requires standalone exact LT support");
        var devCommands = h.getLevel().getServer().getCommands().getDispatcher().getRoot().getChild("ae2lt");
        h.assertTrue((devCommands != null && devCommands.getChild("giveRitual") != null)
                        == PigmeeCompat.hasLightningTech(),
                "The development ritual command must follow LT availability in focused test runs");
        for (String path : List.of("pigmee_item_cell_housing", "pigmee_storage_component",
                "pigmee_storage_cell", "pigmee_mentalmath_unit", "pigmee_pattern_provider",
                "pigmee_molecular_assembler", "pigmee_synthesis_station")) {
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id(path)) == ae,
                    "Incorrect AE2 item registration: " + path);
        }
        for (String path : List.of("pigmee_crystal_catalyzer", "research_note",
                "charred_ritual_fragment")) {
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id(path)) == PigmeeCompat.hasLightningTech(),
                    "Incorrect LT registration: " + path);
        }
        var recipes = h.getLevel().recipeAccess();
        h.assertTrue(recipes.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("pigmee_guide"))).isPresent()
                        == net.neoforged.fml.ModList.get().isLoaded("guideme"),
                "The guide recipe must only load when GuideME is installed");
        for (String path : List.of("pigmee_fumo", "dye_base", "pigmee_bank", "pigmee_tank"))
            h.assertTrue(recipes.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id(path))).isPresent(), "Missing core recipe: " + path);
        for (String path : List.of("pigmee_item_cell_housing", "pigmee_storage_component",
                "pigmee_storage_cell_from_housing", "pigmee_mentalmath_unit", "pigmee_pattern_provider",
                "pigmee_molecular_assembler", "pigmee_synthesis_station", "cell_disassembly/pigmee_storage_cell",
                "dye_base_from_silicon"))
            h.assertTrue(recipes.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id(path))).isPresent() == ae, "Incorrect AE2 recipe: " + path);
        var advancements = h.getLevel().getServer().getAdvancements();
        for (String path : List.of("thunderstorm_generator", "observable_black_hole", "multidimensional_expansion")) {
            h.assertTrue(advancements.get(PigmeeCraft.id("main/" + path)) == null,
                    "LT progression must not be owned by Pigmee: " + path);
            var id = net.minecraft.resources.Identifier.fromNamespaceAndPath("ae2lt", "main/" + path);
            h.assertTrue((advancements.get(id) != null) == PigmeeCompat.hasLightningTech(),
                    "LT progression availability is incorrect: " + path);
            h.assertTrue(com.moakiee.pigmeecraft.migration.LegacyPigmeeIds.advancementId(id).equals(id),
                    "LT progression must not be redirected to Pigmee: " + path);
        }
        h.assertTrue((advancements.get(PigmeeCraft.id("main/pig_brain_overload")) != null) == ae,
                "AE2 advancement must follow integration availability");
        h.succeed();
    }

    public static void quartzAndCauldronRecipesWorkWithoutOtherMods(GameTestHelper h) {
        var recipes = h.getLevel().recipeAccess();
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.CLAY_BALL), new ItemStack(Items.QUARTZ)));
        var dye = recipes.byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("dye_base"))).orElseThrow().value();
        h.assertTrue(((net.minecraft.world.item.crafting.CraftingRecipe) dye).matches(input, h.getLevel()),
                "Dye base must accept vanilla quartz");
        var tankRecipe = new com.moakiee.pigmeecraft.recipe.PigmeeTankRecipe();
        var tankInput = CraftingInput.of(2, 1,
                List.of(new ItemStack(PigmeeBlocks.PIGMEE_BANK.get()), new ItemStack(Items.CAULDRON)));
        h.assertTrue(tankRecipe.matches(tankInput, h.getLevel()), "Empty bank and cauldron must craft a tank");
        h.succeed();
    }

    public static void coreCanBeAcquiredOnIronInEveryEnvironment(GameTestHelper h) {
        BlockPos floor = new BlockPos(2, 1, 2);
        h.setBlock(floor, Blocks.IRON_BLOCK);
        var pig = h.spawn(EntityTypes.PIG, floor.above());
        pig.setPos(h.absolutePos(floor).getX() + 0.5, h.absolutePos(floor).getY() + 1.0,
                h.absolutePos(floor).getZ() + 0.5);
        pig.hurtServer(h.getLevel(), new net.minecraft.world.damagesource.DamageSource(h.getLevel().registryAccess()
                .lookupOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getOrThrow(net.minecraft.world.damagesource.DamageTypes.FALLING_ANVIL), pig), 5);
        h.assertTrue(pig.isRemoved(), "Pig must be converted");
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(h.absolutePos(floor)).inflate(2),
                entity -> entity.getItem().is(PigmeeItems.PIGMEE_CORE.get())).size() == 1,
                "Exactly one reusable core must drop");
        h.succeed();
    }
}
