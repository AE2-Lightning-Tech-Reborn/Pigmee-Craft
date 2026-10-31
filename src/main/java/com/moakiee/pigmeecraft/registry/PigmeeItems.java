package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.item.PigmeeCoreItem;
import com.moakiee.pigmeecraft.item.PigmeeStorageCellItem;
import com.moakiee.pigmeecraft.item.ResearchNoteItem;
import com.moakiee.pigmeecraft.item.WoodenPigmeeWingsItem;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(com.moakiee.pigmeecraft.PigmeeCraft.MODID);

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
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ITEMS.registerItem(
                    "research_note", ResearchNoteItem::new, new Item.Properties().stacksTo(16)) : null;

    public static final DeferredItem<Item> CHARRED_RITUAL_FRAGMENT =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ITEMS.registerSimpleItem("charred_ritual_fragment", new Item.Properties()) : null;
}
