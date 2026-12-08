package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.productivebees.PigBeeIntegration;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import cy.jdkdigital.productivebees.common.recipe.AdvancedBeehiveRecipe;
import cy.jdkdigital.productivebees.common.recipe.CentrifugeRecipe;
import cy.jdkdigital.productivebees.init.ModEntities;
import cy.jdkdigital.productivebees.init.ModItems;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigBeeGameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty")
    public static void pigBeeCombHasItsOwnHiveAndCentrifugeRecipes(GameTestHelper helper) {
        var bee = ModEntities.CONFIGURABLE_BEE.get().create(helper.getLevel());
        helper.assertTrue(bee != null, "PB configurable bee missing");
        bee.setBeeType(PigBeeIntegration.BEE_TYPE.toString());
        bee.setDefaultAttributes();
        helper.assertTrue(bee.isFood(new ItemStack(PigmeeItems.HONEY_GLAZED_CARROT.get())),
                "Pig Bees must breed with honey-glazed carrot");
        helper.assertTrue(!bee.isFood(new ItemStack(Items.DANDELION)),
                "Ordinary flowers must not breed Pig Bees");

        var recipes = helper.getLevel().getRecipeManager();
        var hive = (AdvancedBeehiveRecipe) recipes.byKey(PigmeeCraft.id("bee_produce/pig_bee")).orElseThrow();
        var hiveOutputs = hive.getRecipeOutputs();
        helper.assertTrue(hiveOutputs.size() == 1, "Pig Bees must produce one type of comb");
        var drop = hiveOutputs.entrySet().iterator().next();
        ItemStack comb = drop.getKey();
        helper.assertTrue(comb.is(ModItems.CONFIGURABLE_HONEYCOMB.get())
                        && "pigmeecraft:pig_bee".equals(comb.getTagElement("EntityTag").getString("type"))
                        && drop.getValue().getAsIntArray()[2] == 2, "Expected a tagged Pig Bee comb with a 2% drop chance");

        var centrifuge = (CentrifugeRecipe) recipes.byKey(PigmeeCraft.id("centrifuge/honeycomb_pig_bee")).orElseThrow();
        helper.assertTrue(centrifuge.ingredient.test(comb) && !centrifuge.ingredient.test(new ItemStack(comb.getItem())),
                "Only the Pig Bee comb must match its centrifuge input");
        Map<String, Integer> chances = new HashMap<>();
        centrifuge.getRecipeOutputs().forEach((stack, output) ->
                chances.put(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), output.getAsIntArray()[2]));
        helper.assertTrue(chances.equals(Map.of("minecraft:carrot", 10, "minecraft:pink_wool", 4,
                        "pigmeecraft:dye_base", 2, "pigmeecraft:honey_glazed_carrot", 2, "pigmeecraft:pigmee_fumo", 1)),
                "The centrifuge must preserve all five output probabilities");
        var fluid = centrifuge.getFluidOutputs();
        helper.assertTrue(fluid != null && fluid.getSecond() == 10
                        && BuiltInRegistries.FLUID.getKey(fluid.getFirst()).equals(new ResourceLocation("productivebees", "honey")),
                "Each comb must produce 10 mB of honey");
        helper.succeed();
    }
}
