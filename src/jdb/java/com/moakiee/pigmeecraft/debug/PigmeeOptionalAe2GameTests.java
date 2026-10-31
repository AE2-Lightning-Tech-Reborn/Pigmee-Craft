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
    public static void pigmeeTooltipsAndLightningMixinFollowLightningTech(GameTestHelper h) {
        boolean lt = PigmeeCompat.hasLightningTech();
        var plugin = new com.moakiee.pigmeecraft.mixin.PigmeeMixinPlugin();
        h.assertTrue(plugin.shouldApplyMixin("net.minecraft.client.renderer.entity.LightningBoltRenderer",
                "com.moakiee.pigmeecraft.mixin.lt.LightningBoltRendererMixin") == lt,
                "Lightning render integration must be disabled without LT");
        for (var item : List.of(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(),
                PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get(), PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get(),
                PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get())) {
            var stack = new ItemStack(item);
            var keys = stack.getTooltipLines(net.minecraft.world.item.Item.TooltipContext.of(h.getLevel()),
                    null, net.minecraft.world.item.TooltipFlag.NORMAL).stream()
                    .map(net.minecraft.network.chat.Component::getContents)
                    .filter(net.minecraft.network.chat.contents.TranslatableContents.class::isInstance)
                    .map(net.minecraft.network.chat.contents.TranslatableContents.class::cast)
                    .map(net.minecraft.network.chat.contents.TranslatableContents::getKey)
                    .collect(java.util.stream.Collectors.toSet());
            h.assertTrue(keys.contains("tooltip.pigmeecraft.lt.lightning_sense") == lt,
                    "Lightning tooltip does not match installed LT: " + item);
            h.assertTrue(keys.contains("tooltip.pigmeecraft.lt.creative_conversion")
                    == (lt && item == PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get()),
                    "Conversion description must be limited to Creative Pigmee with LT");
            h.assertTrue(keys.contains("tooltip.pigmeecraft.lt.rainbow_acquisition")
                    == (lt && (item == PigmeeFumos.PIGMEE_FUMO_ITEM.get()
                            || item == PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get())),
                    "LT rainbow acquisition hint appeared in the wrong environment");
            if (!lt) h.assertTrue(keys.stream().noneMatch(key -> key.startsWith("tooltip.pigmeecraft.lt.")),
                    "Standalone Pigmee must not advertise LT features");
            if (item == PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get())
                h.assertTrue(keys.contains("tooltip.pigmeecraft.flying_pigmee_fumo.3"),
                        "Native flying ability must remain visible in every environment");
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
        for (String path : List.of("pigmee_fumo", "dye_base", "pigmee_bank", "pigmee_tank"))
            h.assertTrue(recipes.byKey(PigmeeCraft.id(path)).isPresent(), "Missing core recipe: " + path);
        for (String path : List.of("pigmee_item_cell_housing", "pigmee_storage_component",
                "pigmee_storage_cell_from_housing", "pigmee_mentalmath_unit", "pigmee_pattern_provider",
                "pigmee_molecular_assembler", "pigmee_synthesis_station", "cell_disassembly/pigmee_storage_cell",
                "dye_base_from_silicon"))
            h.assertTrue(recipes.byKey(PigmeeCraft.id(path)).isPresent() == ae, "Incorrect AE2 recipe: " + path);
        var advancements = h.getLevel().getServer().getAdvancements();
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
