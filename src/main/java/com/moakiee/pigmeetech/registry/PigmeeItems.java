package com.moakiee.pigmeetech.registry;

import com.moakiee.pigmeetech.item.PigmeeCoreItem;
import com.moakiee.pigmeetech.item.PigmeeStorageCellItem;
import com.moakiee.pigmeetech.item.ResearchNoteItem;
import com.moakiee.pigmeetech.item.WoodenPigmeeWingsItem;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(com.moakiee.pigmeetech.PigmeeTech.MODID);

    public static final DeferredItem<Item> DYE_BASE = ITEMS.registerSimpleItem("dye_base");

    public static final DeferredItem<WoodenPigmeeWingsItem> WOODEN_PIGMEE_WINGS =
            ITEMS.registerItem("wooden_pigmee_wings", WoodenPigmeeWingsItem::new);

    public static final DeferredItem<Item> PIGMEE_ITEM_CELL_HOUSING =
            ITEMS.registerSimpleItem("pigmee_item_cell_housing", new Item.Properties());

    public static final DeferredItem<PigmeeCoreItem> PIGMEE_CORE =
            ITEMS.registerItem(
                    "pigmee_core", PigmeeCoreItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<Item> PIGMEE_STORAGE_COMPONENT =
            ITEMS.registerSimpleItem("pigmee_storage_component", new Item.Properties());

    public static final DeferredItem<PigmeeStorageCellItem> PIGMEE_STORAGE_CELL =
            ITEMS.register(
                    "pigmee_storage_cell", () -> new PigmeeStorageCellItem(new Item.Properties()));

    public static final DeferredItem<ResearchNoteItem> RESEARCH_NOTE =
            com.moakiee.pigmeetech.integration.PigmeeCompat.hasLightningTech() ? ITEMS.registerItem(
                    "research_note", ResearchNoteItem::new, new Item.Properties().stacksTo(16)) : null;

    public static final DeferredItem<Item> CHARRED_RITUAL_FRAGMENT =
            com.moakiee.pigmeetech.integration.PigmeeCompat.hasLightningTech() ? ITEMS.registerSimpleItem("charred_ritual_fragment", new Item.Properties()) : null;
}
