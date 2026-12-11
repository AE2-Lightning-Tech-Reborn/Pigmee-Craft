package com.moakiee.pigmeecraft.integration.cataclysm;

import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

public final class CataclysmPigmees {
    public enum Variant {
        IGNIS("ignis", Rarity.EPIC),
        MONSTROSITY("monstrosity", Rarity.EPIC),
        SCYLLA("scylla", Rarity.EPIC),
        MALEDICTUS("maledictus", Rarity.EPIC),
        REMNANT("remnant", Rarity.EPIC),
        LEVIATHAN("leviathan", Rarity.EPIC),
        HARBINGER("harbinger", Rarity.EPIC),
        GUARDIAN("guardian", Rarity.EPIC);

        public final String id;
        private final Rarity rarity;

        Variant(String name, Rarity rarity) {
            this.id = name + "_pigmee_fumo";
            this.rarity = rarity;
        }
    }

    private static final Map<Variant, DeferredBlock<CataclysmPigmeeBlock>> BLOCKS = new EnumMap<>(Variant.class);
    private static final Map<Variant, DeferredItem<CataclysmPigmeeItem>> ITEMS = new EnumMap<>(Variant.class);

    private CataclysmPigmees() {}

    public static void register(IEventBus bus) {
        for (Variant variant : Variant.values()) {
            var block = PigmeeBlocks.BLOCKS.register(variant.id, () -> new CataclysmPigmeeBlock(variant));
            BLOCKS.put(variant, block);
            ITEMS.put(variant, PigmeeItems.ITEMS.register(variant.id, () -> new CataclysmPigmeeItem(
                    block.get(),
                    new Item.Properties().rarity(variant.rarity).stacksTo(1).fireResistant(),
                    variant)));
        }
        if (loaded()) {
            CataclysmEventHandler.register();
        }
    }

    public static boolean loaded() {
        return ModList.get().isLoaded("cataclysm");
    }

    public static CataclysmPigmeeItem item(Variant variant) {
        return ITEMS.get(variant).get();
    }

    public static CataclysmPigmeeBlock block(Variant variant) {
        return BLOCKS.get(variant).get();
    }

    public static boolean is(ItemStack stack, Variant variant) {
        return stack.getItem() instanceof CataclysmPigmeeItem item && item.variant() == variant;
    }

    public static void addBlocks(Collection<Block> blocks) {
        BLOCKS.values().forEach(holder -> blocks.add(holder.get()));
    }

    public static void addCreativeItems(CreativeModeTab.Output output) {
        if (loaded()) {
            ITEMS.values().forEach(output::accept);
        }
    }
}
