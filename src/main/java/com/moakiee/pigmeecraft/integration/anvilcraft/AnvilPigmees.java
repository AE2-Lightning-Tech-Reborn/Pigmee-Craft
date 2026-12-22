package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.RegistryObject;

public final class AnvilPigmees {
    public enum Variant {
        ROYAL("royal", Rarity.UNCOMMON),
        EMBER("ember", Rarity.RARE),
        FROST("frost", Rarity.RARE),
        TRANSCENDENT("transcendent", Rarity.EPIC);

        final String id;
        private final Rarity rarity;
        Variant(String name, Rarity rarity) {
            this.id = name + "_pigmee_fumo";
            this.rarity = rarity;
        }
    }

    private static final Map<Variant, RegistryObject<AnvilPigmeeBlock>> BLOCKS = new EnumMap<>(Variant.class);
    private static final Map<Variant, RegistryObject<AnvilPigmeeItem>> ITEMS = new EnumMap<>(Variant.class);
    private static RegistryObject<Item> enchantedGoldenCarrot;

    public static void register() {
        for (Variant variant : Variant.values()) {
            var block = PigmeeBlocks.BLOCKS.register(variant.id, () -> new AnvilPigmeeBlock(variant));
            BLOCKS.put(variant, block);
            ITEMS.put(variant, PigmeeItems.ITEMS.register(variant.id, () -> new AnvilPigmeeItem(
                    block.get(), itemProperties(variant), variant)));
        }
        enchantedGoldenCarrot = PigmeeItems.ITEMS.register(
                "enchanted_golden_carrot", () -> new Item(new Item.Properties().rarity(Rarity.RARE).food(Foods.GOLDEN_CARROT)) {
                    @Override
                    public boolean isFoil(net.minecraft.world.item.ItemStack stack) {
                        return true;
                    }
                });
    }

    private static Item.Properties itemProperties(Variant variant) {
        var properties = new Item.Properties().rarity(variant.rarity).stacksTo(1);
        return variant == Variant.TRANSCENDENT ? properties.fireResistant() : properties;
    }

    public static boolean loaded() {
        return ModList.get().isLoaded("anvilcraft");
    }

    public static AnvilPigmeeItem item(Variant variant) {
        return ITEMS.get(variant).get();
    }

    public static AnvilPigmeeBlock block(Variant variant) {
        return BLOCKS.get(variant).get();
    }

    public static RegistryObject<Item> enchantedGoldenCarrot() {
        return enchantedGoldenCarrot;
    }

    public static void addBlocks(Collection<Block> blocks) {
        BLOCKS.values().forEach(holder -> blocks.add(holder.get()));
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        if (loaded()) {
            ITEMS.values().forEach(holder -> output.accept(holder.get()));
            output.accept(enchantedGoldenCarrot.get());
        }
    }
}
