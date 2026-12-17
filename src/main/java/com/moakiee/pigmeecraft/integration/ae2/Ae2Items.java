package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.item.AdvancedPigmeeStorageCellItem;
import com.moakiee.pigmeecraft.item.PigmeeStorageCellItem;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;

public final class Ae2Items {
    public static final DeferredItem<Item> PIGMEE_ITEM_CELL_HOUSING =
            PigmeeItems.ITEMS.registerSimpleItem("pigmee_item_cell_housing");

    public static final DeferredItem<Item> PIGMEE_STORAGE_COMPONENT =
            PigmeeItems.ITEMS.registerSimpleItem("pigmee_storage_component");

    public static final DeferredItem<PigmeeStorageCellItem> PIGMEE_STORAGE_CELL =
            PigmeeItems.ITEMS.register(
                    "pigmee_storage_cell",
                    id -> new PigmeeStorageCellItem(PigmeeItems.registeredProperties(new Item.Properties(), id)));

    public static final DeferredItem<AdvancedPigmeeStorageCellItem> ADVANCED_PIGMEE_STORAGE_CELL =
            PigmeeItems.ITEMS.register(
                    "advanced_pigmee_storage_cell",
                    id -> new AdvancedPigmeeStorageCellItem(PigmeeItems.registeredProperties(new Item.Properties(), id)));
}
