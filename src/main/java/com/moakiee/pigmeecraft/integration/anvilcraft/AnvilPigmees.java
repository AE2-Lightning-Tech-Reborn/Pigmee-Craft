package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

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

    private static final Map<Variant, DeferredBlock<AnvilPigmeeBlock>> BLOCKS = new EnumMap<>(Variant.class);
    private static final Map<Variant, DeferredItem<AnvilPigmeeItem>> ITEMS = new EnumMap<>(Variant.class);
    private static DeferredItem<Item> enchantedGoldenCarrot;

    public static void register(IEventBus bus) {
        for (Variant variant : Variant.values()) {
            var block = PigmeeBlocks.registerBareBlock(variant.id, () -> new AnvilPigmeeBlock(variant));
            BLOCKS.put(variant, block);
            ITEMS.put(variant, PigmeeItems.ITEMS.register(variant.id, id -> new AnvilPigmeeItem(
                    block.get(),
                    PigmeeItems.registeredProperties(new Item.Properties().rarity(variant.rarity).stacksTo(1), id)
                            .useBlockDescriptionPrefix(),
                    variant)));
        }
        enchantedGoldenCarrot = PigmeeItems.ITEMS.register(
                "enchanted_golden_carrot", id -> new Item(PigmeeItems.registeredProperties(
                        new Item.Properties().rarity(Rarity.RARE)
                                .food(Foods.GOLDEN_CARROT)
                                .component(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true),
                        id)));
        if (loaded()) bus.addListener(AnvilCraftRuntime::addEternalComponent);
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

    public static DeferredItem<Item> enchantedGoldenCarrot() {
        return enchantedGoldenCarrot;
    }

    public static void addBlocks(Collection<Block> blocks) {
        BLOCKS.values().forEach(holder -> blocks.add(holder.get()));
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        if (loaded()) {
            ITEMS.values().forEach(output::accept);
            output.accept(enchantedGoldenCarrot);
        }
    }
}
