package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeOptionalAe2GameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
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
        if (lt) items.add(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get());
        if (PigmeeCompat.hasAe2()) items.add(BuiltInRegistries.ITEM.get(PigmeeCraft.id("pigmee_mentalmath_unit")));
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
            var expected = java.util.stream.IntStream.rangeClosed(1, lines)
                    .mapToObj(line -> "tooltip.pigmeecraft." + path + "." + line).toList();
            h.assertTrue(keys.equals(expected), "Pigmee tooltip must stay fixed in every environment: " + path + " " + keys);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void registrationsAndRecipesMatchInstalledIntegrations(GameTestHelper h) {
        boolean ae = PigmeeCompat.hasAe2();
        for (String path : List.of("pigmee_item_cell_housing", "pigmee_storage_component",
                "pigmee_storage_cell", "pigmee_mentalmath_unit", "pigmee_pattern_provider",
                "pigmee_molecular_assembler", "pigmee_synthesis_station")) {
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id(path)) == ae,
                    "Incorrect AE2 item registration: " + path);
        }
        for (String path : List.of("pigmee_crystal_catalyzer", "research_note",
                "charred_ritual_fragment", "hyperdimensional_pigmee_fumo")) {
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id(path)) == PigmeeCompat.hasLightningTech(),
                    "Incorrect LT registration: " + path);
        }
        var recipes = h.getLevel().getRecipeManager();
        h.assertTrue(recipes.byKey(PigmeeCraft.id("pigmee_guide")).isPresent()
                        == net.neoforged.fml.ModList.get().isLoaded("guideme"),
                "The guide recipe must only load when GuideME is installed");
        for (String path : List.of("pigmee_fumo", "dye_base", "pigmee_bank", "pigmee_tank"))
            h.assertTrue(recipes.byKey(PigmeeCraft.id(path)).isPresent(), "Missing core recipe: " + path);
        for (String path : List.of("pigmee_item_cell_housing", "pigmee_storage_component",
                "pigmee_storage_cell_from_housing", "pigmee_mentalmath_unit", "pigmee_pattern_provider",
                "pigmee_molecular_assembler", "pigmee_synthesis_station", "cell_disassembly/pigmee_storage_cell",
                "dye_base_from_silicon"))
            h.assertTrue(recipes.byKey(PigmeeCraft.id(path)).isPresent() == ae, "Incorrect AE2 recipe: " + path);
        var advancements = h.getLevel().getServer().getAdvancements();
        for (String path : List.of("thunderstorm_generator", "observable_black_hole", "multidimensional_expansion")) {
            h.assertTrue(advancements.get(PigmeeCraft.id("main/" + path)) == null,
                    "LT progression must not be owned by Pigmee: " + path);
            var id = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("ae2lt", "main/" + path);
            h.assertTrue((advancements.get(id) != null) == PigmeeCompat.hasLightningTech(),
                    "LT progression availability is incorrect: " + path);
            h.assertTrue(com.moakiee.pigmeecraft.migration.LegacyPigmeeIds.advancementId(id).equals(id),
                    "LT progression must not be redirected to Pigmee: " + path);
        }
        h.assertTrue((advancements.get(PigmeeCraft.id("main/pig_brain_overload")) != null) == ae,
                "AE2 advancement must follow integration availability");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void quartzAndCauldronRecipesWorkWithoutOtherMods(GameTestHelper h) {
        var recipes = h.getLevel().getRecipeManager();
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.CLAY_BALL), new ItemStack(Items.QUARTZ)));
        var dye = recipes.byKey(PigmeeCraft.id("dye_base")).orElseThrow().value();
        h.assertTrue(((net.minecraft.world.item.crafting.CraftingRecipe) dye).matches(input, h.getLevel()),
                "Dye base must accept vanilla quartz");
        var tankRecipe = new com.moakiee.pigmeecraft.recipe.PigmeeTankRecipe(
                net.minecraft.world.item.crafting.CraftingBookCategory.MISC);
        var tankInput = CraftingInput.of(2, 1,
                List.of(new ItemStack(PigmeeBlocks.PIGMEE_BANK.get()), new ItemStack(Items.CAULDRON)));
        h.assertTrue(tankRecipe.matches(tankInput, h.getLevel()), "Empty bank and cauldron must craft a tank");
        h.succeed();
    }

    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void standaloneCoreCanBeAcquiredOnIron(GameTestHelper h) {
        if (PigmeeCompat.hasAe2()) { h.succeed(); return; }
        BlockPos floor = new BlockPos(2, 1, 2);
        h.setBlock(floor, Blocks.IRON_BLOCK);
        var pig = h.spawn(EntityType.PIG, floor.above());
        pig.setPos(h.absolutePos(floor).getX() + 0.5, h.absolutePos(floor).getY() + 1.0,
                h.absolutePos(floor).getZ() + 0.5);
        pig.hurt(new net.minecraft.world.damagesource.DamageSource(h.getLevel().registryAccess()
                .registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE)
                .getHolderOrThrow(net.minecraft.world.damagesource.DamageTypes.FALLING_ANVIL), pig), 5);
        h.assertTrue(pig.isRemoved(), "Pig must be converted");
        h.assertTrue(h.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(h.absolutePos(floor)).inflate(2),
                entity -> entity.getItem().is(PigmeeItems.PIGMEE_CORE.get())).size() == 1,
                "Exactly one reusable core must drop");
        h.succeed();
    }
}
