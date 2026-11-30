package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.item.PigmeeStorageCellItem;
import com.moakiee.pigmeecraft.item.AdvancedPigmeeStorageCellItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.BlockItem;
import net.minecraftforge.registries.RegistryObject;

public final class Ae2Items {
    public static final RegistryObject<Item> PIGMEE_CRYSTAL_CATALYZER =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                    ? PigmeeItems.ITEMS.register("pigmee_crystal_catalyzer",
                            () -> new BlockItem(Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER.get(), new Item.Properties()))
                    : null;

    public static final RegistryObject<Item> PIGMEE_ITEM_CELL_HOUSING =
            PigmeeItems.ITEMS.register("pigmee_item_cell_housing", () -> new Item(new Item.Properties()));

    public static final RegistryObject<Item> PIGMEE_STORAGE_COMPONENT =
            PigmeeItems.ITEMS.register("pigmee_storage_component", () -> new Item(new Item.Properties()));

    public static final RegistryObject<PigmeeStorageCellItem> PIGMEE_STORAGE_CELL =
            PigmeeItems.ITEMS.register(
                    "pigmee_storage_cell", () -> new PigmeeStorageCellItem(new Item.Properties(),
                            PIGMEE_STORAGE_COMPONENT.get(), PIGMEE_ITEM_CELL_HOUSING.get()));

    public static final RegistryObject<AdvancedPigmeeStorageCellItem> ADVANCED_PIGMEE_STORAGE_CELL =
            PigmeeItems.ITEMS.register("advanced_pigmee_storage_cell",
                    () -> new AdvancedPigmeeStorageCellItem(new Item.Properties(), PIGMEE_ITEM_CELL_HOUSING.get()));
}
