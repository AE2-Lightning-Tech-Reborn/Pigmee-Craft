package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;

import appeng.api.crafting.PatternDetailsHelper;
import appeng.crafting.pattern.AECraftingPattern;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.recipe.RainbowPigmeeDyeRecipe;
import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

public final class RainbowPigmeeGameTests {
    private static final BlockPos POS = new BlockPos(3, 2, 3);

    private static RecipeHolder<CraftingRecipe> recipe(GameTestHelper h, DyeColor color) {
        var holder = h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE,
                Identifier.parse("ae2lt:rainbow_dye/" + color.getName()))).orElseThrow();
        return new RecipeHolder<>(holder.id(), (CraftingRecipe) holder.value());
    }

    private static ItemStack named(boolean rainbow, int count, String name) {
        var stack = new ItemStack(rainbow ? PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get() : PigmeeFumos.PIGMEE_FUMO_ITEM.get(), count);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        stack.set(DataComponents.REPAIR_COST, 7);
        return stack;
    }

    private static List<ItemStack> ingredients(CraftingRecipe recipe) {
        var layout = recipe instanceof RainbowPigmeeDyeRecipe dye ? dye.getIngredients()
                : ((net.minecraft.world.item.crafting.ShapedRecipe) recipe).getIngredients();
        return layout.stream().map(i -> i.isEmpty() ? ItemStack.EMPTY : new ItemStack(i.orElseThrow().items().findFirst().orElseThrow())).toList();
    }

    public static void allLayoutsAreUniqueAndNetworkSerializable(GameTestHelper h) {
        var recipes = new ArrayList<RainbowPigmeeDyeRecipe>();
        for (var color : DyeColor.values()) {
            var recipe = (RainbowPigmeeDyeRecipe) recipe(h, color).value();
            recipes.add(recipe);
            var input = CraftingInput.of(3, 3, ingredients(recipe));
            h.assertTrue(recipe.matches(input, h.getLevel()) && !recipe.isSpecial(), "Visible exact shaped recipe " + color);
            var buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), h.getLevel().registryAccess());
            try {
                PigmeeRecipeTypes.RAINBOW_PIGMEE_DYE_SERIALIZER.get().streamCodec().encode(buffer, recipe);
                var copy = PigmeeRecipeTypes.RAINBOW_PIGMEE_DYE_SERIALIZER.get().streamCodec().decode(buffer);
                h.assertTrue(copy.matches(input, h.getLevel()) && copy.assemble(input).getCount() == 4,
                        "Network recipe changed " + color);
            } finally { buffer.release(); }
        }
        int layouts = 0;
        // Every possible arrangement, including 0..8 bases: no ambiguous, cheaper or shifted recipe.
        int[] outer = {0, 1, 2, 3, 5, 6, 7, 8};
        for (int mask = 0; mask < 256; mask++) {
            var items = new ArrayList<ItemStack>();
            for (int i = 0; i < 9; i++) items.add(ItemStack.EMPTY);
            items.set(4, named(true, 1, "Keep this name"));
            for (int bit = 0; bit < 8; bit++) if ((mask & (1 << bit)) != 0) items.set(outer[bit], new ItemStack(PigmeeItems.DYE_BASE.get()));
            var input = CraftingInput.of(3, 3, items);
            long count = recipes.stream().filter(r -> r.matches(input, h.getLevel())).count();
            h.assertTrue(count <= 1, "Ambiguous dye layout " + mask);
            if (count == 1) {
                h.assertTrue(Integer.bitCount(mask) == 4, "Dye must cost exactly four bases");
                layouts++;
            }
        }
        h.assertTrue(layouts == 16, "Expected exactly 16 accepted layouts, got " + layouts);
        h.succeed();
    }

    public static void allDyesCraftAndShiftCraftWithReusableNamedCatalyst(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "RainbowQA"));
        h.setBlock(POS, Blocks.CRAFTING_TABLE);
        for (var color : DyeColor.values()) {
            player.getInventory().clearContent();
            var recipe = recipe(h, color).value();
            var menu = new CraftingMenu(31, player.getInventory(), ContainerLevelAccess.create(h.getLevel(), h.absolutePos(POS)));
            player.containerMenu = menu;
            var items = ingredients(recipe);
            for (int i = 0; i < 9; i++) menu.getSlot(i + 1).set(i == 4 ? named(true, 2, "My catalyst")
                    : items.get(i).isEmpty() ? ItemStack.EMPTY : items.get(i).copyWithCount(3));
            var output = recipe.assemble(CraftingInput.of(3, 3, items));
            menu.clicked(0, 0, ContainerInput.PICKUP, player);
            h.assertTrue(ItemStack.matches(menu.getCarried(), output), "Native crafting result " + color);
            player.getInventory().add(menu.getCarried());
            menu.setCarried(ItemStack.EMPTY);
            menu.clicked(0, 0, ContainerInput.QUICK_MOVE, player);
            h.assertTrue(player.getInventory().getNonEquipmentItems().stream().filter(s -> s.is(output.getItem())).mapToInt(ItemStack::getCount).sum() == 12,
                    "Three crafts must yield twelve dyes " + color);
            h.assertTrue(ItemStack.matches(menu.getSlot(5).getItem(), named(true, 2, "My catalyst")), "Catalyst count/components changed");
            h.assertTrue(menu.getSlot(0).getItem().isEmpty(), "Crafting must stop when bases run out");
        }
        h.succeed();
    }

    public static final class Ae2 {
        public static void ae2PatternsPreserveEveryColourAndReturnTheCatalyst(GameTestHelper h) {
            for (var color : DyeColor.values()) {
                var holder = recipe(h, color);
                var items = new ArrayList<>(ingredients(holder.value()));
                items.set(4, named(true, 1, "Encoded catalyst"));
                var input = CraftingInput.of(3, 3, items);
                var expected = holder.value().assemble(input);
                var encoded = PatternDetailsHelper.encodeCraftingPattern(holder, items.toArray(ItemStack[]::new), expected, false, false);
                var decoded = PatternDetailsHelper.decodePattern(encoded, h.getLevel());
                h.assertTrue(decoded instanceof AECraftingPattern, "AE2 cannot decode " + color);
                var pattern = (AECraftingPattern) decoded;
                h.assertTrue(ItemStack.matches(pattern.assemble(input, h.getLevel()), expected), "AE2 changed dye " + color);
                h.assertTrue(ItemStack.matches(pattern.getRemainingItems(input).get(4), items.get(4)), "AE2 lost reusable Pigmee " + color);
            }
            h.succeed();
        }

        public static void baseRecipeAndWrongCatalysts(GameTestHelper h) {
            var base = (CraftingRecipe) h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Identifier.parse("pigmeecraft:dye_base_from_silicon"))).orElseThrow().value();
            var input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.CLAY_BALL), appeng.core.definitions.AEItems.SILICON.stack()));
            h.assertTrue(base.matches(input, h.getLevel()) && base.assemble(input).getCount() == 4, "Clay and silicon yield four bases");
            for (var color : DyeColor.values()) {
                var recipe = recipe(h, color).value();
                for (var wrong : List.of(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get(), PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get())) {
                    var items = new ArrayList<>(ingredients(recipe)); items.set(4, new ItemStack(wrong));
                    h.assertTrue(!recipe.matches(CraftingInput.of(3, 3, items), h.getLevel()), "Wrong catalyst accepted");
                }
            }
            h.succeed();
        }
    }

    public static void rainbowPigmeeHasStandardCraftingRecipe(GameTestHelper h) {
        var holder = h.getLevel().recipeAccess()
                .byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Identifier.parse("pigmeecraft:rainbow_pigmee_fumo"))).orElseThrow();
        var recipe = (CraftingRecipe) holder.value();
        var stacks = new ArrayList<>(ingredients(recipe));
        stacks.set(4, named(false, 1, "jeb_"));
        var input = CraftingInput.of(3, 3, stacks);
        h.assertTrue(recipe.matches(input, h.getLevel()) && !recipe.isSpecial(),
                "Rainbow Pigmee should have a standard shaped recipe");
        var result = recipe.assemble(input);
        h.assertTrue(result.is(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get()) && result.getCount() == 1,
                "Rainbow Pigmee recipe must yield one Rainbow Pigmee");
        h.succeed();
    }

    public static void placedPigmeeKeepsItsNameThroughSaveAndDrop(GameTestHelper h) {
        h.setBlock(POS.below(), Blocks.STONE);
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "PlacedPigmeeQA"));
        var stack = named(false, 1, "jeb_");
        var abs = h.absolutePos(POS);
        var context = new BlockPlaceContext(h.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                new BlockHitResult(Vec3.atCenterOf(abs.below()).add(0, 0.5, 0), Direction.UP, abs.below(), false));
        h.assertTrue(((BlockItem) stack.getItem()).place(context).consumesAction(), "Native block placement failed");
        FumoBlockEntity be = h.getBlockEntity(POS, FumoBlockEntity.class);
        h.assertTrue(com.moakiee.pigmeecraft.item.PigmeeEquipment.matchesRainbowName(be.getCustomName()), "Placed block lost its item name");
        var saved = be.saveWithFullMetadata(h.getLevel().registryAccess());
        be.setCustomName(null);
        be.loadWithComponents(com.moakiee.pigmeecraft.util.PigmeeValueIo.input(saved, h.getLevel().registryAccess()));
        h.assertTrue(com.moakiee.pigmeecraft.item.PigmeeEquipment.matchesRainbowName(be.getCustomName()), "Saved name did not reload");
        var drops = Block.getDrops(be.getBlockState(), h.getLevel(), abs, be);
        h.assertTrue(drops.size() == 1 && com.moakiee.pigmeecraft.item.PigmeeEquipment.matchesRainbowName(drops.getFirst().get(DataComponents.CUSTOM_NAME)), "Breaking loses the name");
        h.succeed();
    }
    private static List<net.minecraft.world.level.block.Block> slabs() {
        var list = new ArrayList<net.minecraft.world.level.block.Block>();
        list.add(com.moakiee.pigmeecraft.registry.PigmeeBlocks.PIGMEE_BUILDING_SLAB.get());
        for (var color : DyeColor.values()) {
            list.add(com.moakiee.pigmeecraft.registry.PigmeeBlocks.PIGMEE_BUILDING_SLABS.get(color).get());
            list.add(com.moakiee.pigmeecraft.registry.PigmeeBlocks.PIGMEE_FRAMED_BUILDING_SLABS.get(color).get());
        }
        return list;
    }

    public static void allThirtyThreeSlabsConserveMaterialThroughEveryRecipe(GameTestHelper h) {
        var restore = (CraftingRecipe) h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Identifier.parse("pigmeecraft:pigmee_building_block_from_slabs"))).orElseThrow().value();
        var cuts = h.getLevel().recipeAccess().recipeMap().byType(net.minecraft.world.item.crafting.RecipeType.STONECUTTING);
        for (var slab : slabs()) {
            var stack = new ItemStack(slab);
            var single = new net.minecraft.world.item.crafting.SingleRecipeInput(stack);
            var matched = cuts.stream().filter(r -> r.value().matches(single, h.getLevel())).toList();
            h.assertTrue(matched.size() == 33, "Slabs must only recut into 33 other slabs");
            for (var cut : matched) h.assertTrue(cut.value().assemble(new net.minecraft.world.item.crafting.SingleRecipeInput(stack)).getCount() == 1,
                    "Slab recutting creates extra material");
            h.assertTrue(!restore.matches(CraftingInput.of(1, 1, List.of(stack)), h.getLevel()), "One slab cannot return a full block");
            var input = CraftingInput.of(2, 1, List.of(stack, new ItemStack(slabs().getFirst())));
            h.assertTrue(restore.matches(input, h.getLevel()) && restore.assemble(input).getCount() == 1,
                    "Two mixed slabs should return one base block");
            var id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(slab).getPath();
            var recipe = (CraftingRecipe) h.getLevel().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, Identifier.parse("ae2lt:pigmee_slabs/" + id))).orElseThrow().value();
            var craft = CraftingInput.of(3, 1, ingredients(recipe));
            h.assertTrue(recipe.matches(craft, h.getLevel()) && recipe.assemble(craft).getCount() == 6,
                    "Three blocks must craft six slabs");
        }
        h.succeed();
    }

    public static void slabsHaveNativeShapeWaterloggingAndDoubleDrops(GameTestHelper h) {
        for (var block : slabs()) {
            for (var type : net.minecraft.world.level.block.state.properties.SlabType.values()) {
                var state = block.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, type);
                h.setBlock(POS, state);
                h.assertTrue(!state.hasBlockEntity() && new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state), "Slab should be a simple mineable block");
                var shape = state.getShape(h.getLevel(), h.absolutePos(POS)).bounds();
                double min = type == net.minecraft.world.level.block.state.properties.SlabType.TOP ? 0.5 : 0;
                double max = type == net.minecraft.world.level.block.state.properties.SlabType.BOTTOM ? 0.5 : 1;
                h.assertTrue(shape.minY == min && shape.maxY == max, "Slab collision bounds incorrect");
                var drops = Block.getDrops(state, h.getLevel(), h.absolutePos(POS), null);
                int expected = type == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE ? 2 : 1;
                h.assertTrue(drops.size() == 1 && drops.getFirst().is(block.asItem()) && drops.getFirst().getCount() == expected,
                        "Double slab must drop two slabs");
                if (type != net.minecraft.world.level.block.state.properties.SlabType.DOUBLE) {
                    var wet = state.setValue(net.minecraft.world.level.block.SlabBlock.WATERLOGGED, true);
                    h.assertTrue(wet.getFluidState().isSource(), "Half slab must retain its water");
                }
            }
        }
        h.succeed();
    }

    public static void nativeSlabPlacementMergesTwoAndConsumesExactlyTwoItems(GameTestHelper h) {
        var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "SlabQA"));
        for (var block : slabs()) {
            h.setBlock(POS, Blocks.AIR); h.setBlock(POS.below(), Blocks.STONE);
            var stack = new ItemStack(block, 2);
            var abs = h.absolutePos(POS);
            var first = new BlockPlaceContext(h.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                    new BlockHitResult(Vec3.atCenterOf(abs.below()).add(0, 0.5, 0), Direction.UP, abs.below(), false));
            h.assertTrue(((BlockItem)stack.getItem()).place(first).consumesAction() && stack.getCount() == 1, "First slab placement");
            var second = new BlockPlaceContext(h.getLevel(), player, InteractionHand.MAIN_HAND, stack,
                    new BlockHitResult(Vec3.atCenterOf(abs), Direction.UP, abs, false));
            h.assertTrue(((BlockItem)stack.getItem()).place(second).consumesAction() && stack.isEmpty(), "Second slab placement");
            h.assertTrue(h.getLevel().getBlockState(abs).getValue(net.minecraft.world.level.block.SlabBlock.TYPE)
                    == net.minecraft.world.level.block.state.properties.SlabType.DOUBLE, "Native slab merge failed");
        }
        h.succeed();
    }

}
