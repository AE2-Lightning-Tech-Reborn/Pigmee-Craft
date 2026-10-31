package com.moakiee.pigmeetech.registry;

import com.moakiee.pigmeetech.recipe.CreativePigmeeDuplicationRecipe;
import com.moakiee.pigmeetech.recipe.HyperdimensionalPigmeeConversionRecipe;
import com.moakiee.pigmeetech.recipe.PigmeeBuildingRecipe;
import com.moakiee.pigmeetech.recipe.RainbowPigmeeColorCycleRecipe;
import com.moakiee.pigmeetech.recipe.RainbowPigmeeDyeRecipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeRecipeTypes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(
                    Registries.RECIPE_SERIALIZER, com.moakiee.pigmeetech.PigmeeTech.MODID);

    public static final DeferredHolder<RecipeSerializer<?>,
            RecipeSerializer<com.moakiee.pigmeetech.recipe.PigmeeTankRecipe>> PIGMEE_TANK_SERIALIZER =
            RECIPE_SERIALIZERS.register("pigmee_tank", () -> new SimpleCraftingRecipeSerializer<>(
                    com.moakiee.pigmeetech.recipe.PigmeeTankRecipe::new));

    public static final DeferredRegister<RecipeType<?>> RECIPE_TYPES =
            DeferredRegister.create(
                    Registries.RECIPE_TYPE, com.moakiee.pigmeetech.PigmeeTech.MODID);

    public static final DeferredHolder<
                    RecipeSerializer<?>, RecipeSerializer<CreativePigmeeDuplicationRecipe>>
            CREATIVE_PIGMEE_DUPLICATION_SERIALIZER =
                    RECIPE_SERIALIZERS.register(
                            "creative_pigmee_duplication",
                            () ->
                                    new SimpleCraftingRecipeSerializer<>(
                                            CreativePigmeeDuplicationRecipe::new));

    public static final DeferredHolder<
                    RecipeSerializer<?>, RecipeSerializer<HyperdimensionalPigmeeConversionRecipe>>
            HYPERDIMENSIONAL_PIGMEE_CONVERSION_SERIALIZER =
                    com.moakiee.pigmeetech.integration.PigmeeCompat.hasLightningTech() ? RECIPE_SERIALIZERS.register(
                            "hyperdimensional_pigmee_conversion",
                            () ->
                                    new SimpleCraftingRecipeSerializer<>(
                                            HyperdimensionalPigmeeConversionRecipe::new)) : null;

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PigmeeBuildingRecipe>>
            PIGMEE_BUILDING_SERIALIZER =
                    RECIPE_SERIALIZERS.register(
                            "pigmee_building", PigmeeBuildingRecipe.Serializer::new);

    public static final DeferredHolder<
                    RecipeSerializer<?>, RecipeSerializer<RainbowPigmeeDyeRecipe>>
            RAINBOW_PIGMEE_DYE_SERIALIZER =
                    RECIPE_SERIALIZERS.register(
                            "rainbow_pigmee_dye", RainbowPigmeeDyeRecipe.Serializer::new);

    public static final DeferredHolder<
                    RecipeSerializer<?>, RecipeSerializer<RainbowPigmeeColorCycleRecipe>>
            RAINBOW_PIGMEE_COLOR_CYCLE_SERIALIZER =
                    RECIPE_SERIALIZERS.register(
                            "rainbow_pigmee_color_cycle",
                            () ->
                                    new SimpleCraftingRecipeSerializer<>(
                                            RainbowPigmeeColorCycleRecipe::new));
}
