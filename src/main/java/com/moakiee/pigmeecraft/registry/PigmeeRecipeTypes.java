package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.integration.anvilcraft.FeedTranscendentPigmeeRecipe;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.recipe.CreativePigmeeDuplicationRecipe;
import com.moakiee.pigmeecraft.recipe.HyperdimensionalPigmeeConversionRecipe;
import com.moakiee.pigmeecraft.recipe.PigmeeBuildingRecipe;
import com.moakiee.pigmeecraft.recipe.RainbowPigmeeColorCycleRecipe;
import com.moakiee.pigmeecraft.recipe.RainbowPigmeeDyeRecipe;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeRecipeTypes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(
                    Registries.RECIPE_SERIALIZER, com.moakiee.pigmeecraft.PigmeeCraft.MODID);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<com.moakiee.pigmeecraft.integration.ae2.AdvancedPigmeeCellRecipe>>
            ADVANCED_PIGMEE_CELL = com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2()
            ? RECIPE_SERIALIZERS.register("advanced_pigmee_storage_cell", () -> com.moakiee.pigmeecraft.integration.ae2.AdvancedPigmeeCellRecipe.SERIALIZER) : null;
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<FeedTranscendentPigmeeRecipe>>
            FEED_TRANSCENDENT_PIGMEE = AnvilPigmees.loaded()
                    ? RECIPE_SERIALIZERS.register("feed_transcendent_pigmee",
                            () -> custom(FeedTranscendentPigmeeRecipe::new))
                    : null;

    public static final DeferredHolder<RecipeSerializer<?>,
            RecipeSerializer<com.moakiee.pigmeecraft.recipe.PigmeeTankRecipe>> PIGMEE_TANK_SERIALIZER =
            RECIPE_SERIALIZERS.register("pigmee_tank", () -> custom(
                    com.moakiee.pigmeecraft.recipe.PigmeeTankRecipe::new));

    public static final DeferredHolder<
                    RecipeSerializer<?>, RecipeSerializer<CreativePigmeeDuplicationRecipe>>
            CREATIVE_PIGMEE_DUPLICATION_SERIALIZER =
                    RECIPE_SERIALIZERS.register(
                            "creative_pigmee_duplication",
                            () ->
                                    custom(
                                            CreativePigmeeDuplicationRecipe::new));

    public static final DeferredHolder<
                    RecipeSerializer<?>, RecipeSerializer<HyperdimensionalPigmeeConversionRecipe>>
            HYPERDIMENSIONAL_PIGMEE_CONVERSION_SERIALIZER =
                    com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? RECIPE_SERIALIZERS.register(
                            "hyperdimensional_pigmee_conversion",
                            () ->
                                    custom(
                                            HyperdimensionalPigmeeConversionRecipe::new)) : null;

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<PigmeeBuildingRecipe>>
            PIGMEE_BUILDING_SERIALIZER =
                    RECIPE_SERIALIZERS.register(
                            "pigmee_building", () -> PigmeeBuildingRecipe.Serializer.INSTANCE);

    public static final DeferredHolder<
                    RecipeSerializer<?>, RecipeSerializer<RainbowPigmeeDyeRecipe>>
            RAINBOW_PIGMEE_DYE_SERIALIZER =
                    RECIPE_SERIALIZERS.register(
                            "rainbow_pigmee_dye", () -> RainbowPigmeeDyeRecipe.Serializer.INSTANCE);

    public static final DeferredHolder<
                    RecipeSerializer<?>, RecipeSerializer<RainbowPigmeeColorCycleRecipe>>
            RAINBOW_PIGMEE_COLOR_CYCLE_SERIALIZER =
                    RECIPE_SERIALIZERS.register(
                            "rainbow_pigmee_color_cycle",
                            () ->
                                    custom(
                                            RainbowPigmeeColorCycleRecipe::new));
    private static <T extends net.minecraft.world.item.crafting.CustomRecipe> RecipeSerializer<T> custom(java.util.function.Supplier<T> factory) {
        return new RecipeSerializer<>(com.mojang.serialization.MapCodec.unit(factory), new net.minecraft.network.codec.StreamCodec<>() {
            @Override public T decode(net.minecraft.network.RegistryFriendlyByteBuf buffer) { return factory.get(); }
            @Override public void encode(net.minecraft.network.RegistryFriendlyByteBuf buffer, T recipe) {}
        });
    }
}
