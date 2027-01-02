package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.item.FumoBlockItem;
import com.moakiee.pigmeecraft.item.HakimiItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class PigmeeFumos {
    public static DeferredBlock<FumoBlock> PIGMEE_FUMO;
    public static DeferredItem<FumoBlockItem> PIGMEE_FUMO_ITEM;
    public static DeferredBlock<FumoBlock> HAKIMI_FUMO;
    public static DeferredItem<HakimiItem> HAKIMI_FUMO_ITEM;
    public static DeferredBlock<FumoBlock> RAINBOW_PIGMEE_FUMO;
    public static DeferredBlock<FumoBlock> CREATIVE_PIGMEE_FUMO;
    public static DeferredBlock<FumoBlock> HYPERDIMENSIONAL_PIGMEE_FUMO;
    public static DeferredBlock<FumoBlock> FLYING_PIGMEE_FUMO;
    public static DeferredBlock<FumoBlock> WINGED_PIGMEE_FUMO;
    public static DeferredItem<FumoBlockItem> RAINBOW_PIGMEE_FUMO_ITEM;
    public static DeferredItem<FumoBlockItem> CREATIVE_PIGMEE_FUMO_ITEM;
    public static DeferredItem<FumoBlockItem> HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM;
    public static DeferredItem<FumoBlockItem> FLYING_PIGMEE_FUMO_ITEM;
    public static DeferredItem<FumoBlockItem> WINGED_PIGMEE_FUMO_ITEM;

    public static DeferredBlock<FumoBlock> WORLD_PIGMEE;
    public static DeferredItem<com.moakiee.pigmeecraft.item.WorldPigmeeItem> WORLD_PIGMEE_ITEM;

    public static void register() {
        WORLD_PIGMEE = PigmeeBlocks.registerBareBlock("world_pigmee_fumo", FumoBlock::new);
        WORLD_PIGMEE_ITEM = PigmeeItems.ITEMS.register("world_pigmee_fumo",
                () -> new com.moakiee.pigmeecraft.item.WorldPigmeeItem(WORLD_PIGMEE.get()));
        PIGMEE_FUMO = PigmeeBlocks.registerBareBlock("pigmee_fumo", FumoBlock::new);
        PIGMEE_FUMO_ITEM = PigmeeItems.ITEMS.register("pigmee_fumo",
                id -> new FumoBlockItem(PIGMEE_FUMO.get(),
                        PigmeeItems.registeredProperties(new Item.Properties(), id).useBlockDescriptionPrefix(),
                        "tooltip.pigmeecraft.pigmee_fumo"));
        HAKIMI_FUMO = PigmeeBlocks.registerBareBlock("hakimi_fumo", FumoBlock::new);
        HAKIMI_FUMO_ITEM = PigmeeItems.ITEMS.register("hakimi_fumo",
                id -> new HakimiItem(HAKIMI_FUMO.get(),
                        PigmeeItems.registeredProperties(new Item.Properties(), id).useBlockDescriptionPrefix()));
        WINGED_PIGMEE_FUMO = PigmeeBlocks.registerBareBlock("winged_pigmee_fumo", FumoBlock::new);
        WINGED_PIGMEE_FUMO_ITEM = PigmeeItems.ITEMS.register("winged_pigmee_fumo",
                id -> new FumoBlockItem(WINGED_PIGMEE_FUMO.get(),
                        PigmeeItems.registeredProperties(new Item.Properties().stacksTo(1), id).useBlockDescriptionPrefix(),
                        "tooltip.pigmeecraft.winged_pigmee_fumo"));
        FLYING_PIGMEE_FUMO = PigmeeBlocks.registerBareBlock("flying_pigmee_fumo", FumoBlock::new);
        FLYING_PIGMEE_FUMO_ITEM =
                PigmeeItems.ITEMS.register(
                        "flying_pigmee_fumo",
                        id -> new FumoBlockItem(
                                FLYING_PIGMEE_FUMO.get(),
                                PigmeeItems.registeredProperties(new Item.Properties().rarity(Rarity.EPIC), id)
                                        .useBlockDescriptionPrefix(),
                                "tooltip.pigmeecraft.flying_pigmee_fumo"));
        RAINBOW_PIGMEE_FUMO = PigmeeBlocks.registerBareBlock("rainbow_pigmee_fumo", FumoBlock::new);
        RAINBOW_PIGMEE_FUMO_ITEM =
                PigmeeItems.ITEMS.register(
                        "rainbow_pigmee_fumo",
                        id -> new FumoBlockItem(
                                RAINBOW_PIGMEE_FUMO.get(),
                                PigmeeItems.registeredProperties(new Item.Properties().rarity(Rarity.UNCOMMON), id)
                                        .useBlockDescriptionPrefix(),
                                "tooltip.pigmeecraft.rainbow_pigmee_fumo"));
        CREATIVE_PIGMEE_FUMO = PigmeeBlocks.registerBareBlock("creative_pigmee_fumo", FumoBlock::new);
        CREATIVE_PIGMEE_FUMO_ITEM =
                PigmeeItems.ITEMS.register(
                        "creative_pigmee_fumo",
                        id -> new FumoBlockItem(
                                CREATIVE_PIGMEE_FUMO.get(),
                                PigmeeItems.registeredProperties(new Item.Properties().rarity(Rarity.EPIC), id)
                                        .useBlockDescriptionPrefix(),
                                "tooltip.pigmeecraft.creative_pigmee_fumo"));
        HYPERDIMENSIONAL_PIGMEE_FUMO =
                PigmeeBlocks.registerBareBlock("hyperdimensional_pigmee_fumo", FumoBlock::new);
        HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM =
                PigmeeItems.ITEMS.register(
                        "hyperdimensional_pigmee_fumo",
                        id -> new FumoBlockItem(
                                HYPERDIMENSIONAL_PIGMEE_FUMO.get(),
                                PigmeeItems.registeredProperties(new Item.Properties().rarity(Rarity.EPIC), id)
                                        .useBlockDescriptionPrefix(),
                                "tooltip.pigmeecraft.hyperdimensional_pigmee_fumo"));
    }
}
