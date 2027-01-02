package com.moakiee.pigmeecraft.registry;


import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.client.render.FlyingPigmeeItemRenderer;
import com.moakiee.pigmeecraft.client.render.HyperdimensionalPigmeeItemRenderer;
import com.moakiee.pigmeecraft.item.FumoBlockItem;
import com.moakiee.pigmeecraft.item.HakimiItem;

import java.util.function.Consumer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import net.minecraftforge.registries.RegistryObject;

public final class PigmeeFumos {
    public static RegistryObject<FumoBlock> PIGMEE_FUMO;
    public static RegistryObject<FumoBlockItem> PIGMEE_FUMO_ITEM;
    public static RegistryObject<FumoBlock> HAKIMI_FUMO;
    public static RegistryObject<HakimiItem> HAKIMI_FUMO_ITEM;
    public static RegistryObject<FumoBlock> RAINBOW_PIGMEE_FUMO;
    public static RegistryObject<FumoBlock> CREATIVE_PIGMEE_FUMO;
    public static RegistryObject<FumoBlock> HYPERDIMENSIONAL_PIGMEE_FUMO;
    public static RegistryObject<FumoBlock> FLYING_PIGMEE_FUMO;
    public static RegistryObject<FumoBlock> WINGED_PIGMEE_FUMO;
    public static RegistryObject<FumoBlockItem> RAINBOW_PIGMEE_FUMO_ITEM;
    public static RegistryObject<FumoBlockItem> CREATIVE_PIGMEE_FUMO_ITEM;
    public static RegistryObject<FumoBlockItem> HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM;
    public static RegistryObject<FumoBlockItem> FLYING_PIGMEE_FUMO_ITEM;
    public static RegistryObject<FumoBlockItem> WINGED_PIGMEE_FUMO_ITEM;

    public static RegistryObject<FumoBlock> WORLD_PIGMEE;
    public static RegistryObject<com.moakiee.pigmeecraft.item.WorldPigmeeItem> WORLD_PIGMEE_ITEM;

    public static void register() {
        WORLD_PIGMEE = PigmeeBlocks.BLOCKS.register("world_pigmee_fumo", FumoBlock::new);
        WORLD_PIGMEE_ITEM = PigmeeItems.ITEMS.register("world_pigmee_fumo",
                () -> new com.moakiee.pigmeecraft.item.WorldPigmeeItem(WORLD_PIGMEE.get()));
        PIGMEE_FUMO = PigmeeBlocks.BLOCKS.register("pigmee_fumo", FumoBlock::new);
        PIGMEE_FUMO_ITEM = PigmeeItems.ITEMS.register("pigmee_fumo",
                () -> new FumoBlockItem(PIGMEE_FUMO.get(), new Item.Properties(),
                        "tooltip.pigmeecraft.pigmee_fumo"));
        HAKIMI_FUMO = PigmeeBlocks.BLOCKS.register("hakimi_fumo", FumoBlock::new);
        HAKIMI_FUMO_ITEM = PigmeeItems.ITEMS.register("hakimi_fumo",
                () -> new HakimiItem(HAKIMI_FUMO.get(), new Item.Properties()));
        WINGED_PIGMEE_FUMO = PigmeeBlocks.BLOCKS.register("winged_pigmee_fumo", FumoBlock::new);
        WINGED_PIGMEE_FUMO_ITEM = PigmeeItems.ITEMS.register("winged_pigmee_fumo",
                () -> new FumoBlockItem(WINGED_PIGMEE_FUMO.get(), new Item.Properties().stacksTo(1),
                        "tooltip.pigmeecraft.winged_pigmee_fumo"));
        FLYING_PIGMEE_FUMO = PigmeeBlocks.BLOCKS.register("flying_pigmee_fumo", FumoBlock::new);
        FLYING_PIGMEE_FUMO_ITEM =
                PigmeeItems.ITEMS.register(
                        "flying_pigmee_fumo",
                        () ->
                                new FumoBlockItem(
                                        FLYING_PIGMEE_FUMO.get(),
                                        new Item.Properties().rarity(Rarity.EPIC),
                                        "tooltip.pigmeecraft.flying_pigmee_fumo") {
                                    @Override
                                    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
                                        FlyingPigmeeItemRenderer.initializeClient(consumer);
                                    }
                                });
        RAINBOW_PIGMEE_FUMO = PigmeeBlocks.BLOCKS.register("rainbow_pigmee_fumo", FumoBlock::new);
        RAINBOW_PIGMEE_FUMO_ITEM =
                PigmeeItems.ITEMS.register(
                        "rainbow_pigmee_fumo",
                        () ->
                                surfaceItem(RAINBOW_PIGMEE_FUMO.get(), Rarity.UNCOMMON,
                                        "tooltip.pigmeecraft.rainbow_pigmee_fumo"));
        CREATIVE_PIGMEE_FUMO = PigmeeBlocks.BLOCKS.register("creative_pigmee_fumo", FumoBlock::new);
        CREATIVE_PIGMEE_FUMO_ITEM =
                PigmeeItems.ITEMS.register(
                        "creative_pigmee_fumo",
                        () ->
                                new FumoBlockItem(
                                        CREATIVE_PIGMEE_FUMO.get(),
                                        new Item.Properties().rarity(Rarity.EPIC),
                                        "tooltip.pigmeecraft.creative_pigmee_fumo"));
        HYPERDIMENSIONAL_PIGMEE_FUMO =
                PigmeeBlocks.BLOCKS.register("hyperdimensional_pigmee_fumo", FumoBlock::new);
        HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM =
                PigmeeItems.ITEMS.register(
                        "hyperdimensional_pigmee_fumo",
                        () ->
                                surfaceItem(HYPERDIMENSIONAL_PIGMEE_FUMO.get(), Rarity.EPIC,
                                        "tooltip.pigmeecraft.hyperdimensional_pigmee_fumo"));
    }

    private static FumoBlockItem surfaceItem(FumoBlock block, Rarity rarity, String tooltipKey) {
        return new FumoBlockItem(block, new Item.Properties().rarity(rarity), tooltipKey) {
            @Override
            public void initializeClient(Consumer<IClientItemExtensions> consumer) {
                consumer.accept(HyperdimensionalPigmeeItemRenderer.EXTENSIONS);
            }
        };
    }
}
