package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.item.HoneyGlazedCarrotItem;
import com.moakiee.pigmeecraft.item.PigmeeCoreItem;
import com.moakiee.pigmeecraft.item.ResearchNoteItem;
import com.moakiee.pigmeecraft.item.WoodenPigmeeWingsItem;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(PigmeeCraft.MODID);

    public static Item.Properties registeredProperties(Item.Properties properties, Identifier id) {
        return properties.setId(ResourceKey.create(Registries.ITEM, id));
    }

    public static final DeferredItem<com.moakiee.pigmeecraft.item.StoryBookItem> STORY_BOOK =
            ITEMS.registerItem("pigmee_world", com.moakiee.pigmeecraft.item.StoryBookItem::new,
                    properties -> properties.stacksTo(1));
    public static final DeferredItem<Item> DYE_BASE = ITEMS.registerSimpleItem("dye_base");

    public static final DeferredItem<HoneyGlazedCarrotItem> HONEY_GLAZED_CARROT =
            ITEMS.registerItem("honey_glazed_carrot", HoneyGlazedCarrotItem::new);

    public static final DeferredItem<WoodenPigmeeWingsItem> WOODEN_PIGMEE_WINGS =
            ITEMS.registerItem("wooden_pigmee_wings", WoodenPigmeeWingsItem::new);

    public static final DeferredItem<PigmeeCoreItem> PIGMEE_CORE =
            ITEMS.registerItem(
                    "pigmee_core", PigmeeCoreItem::new, () -> new Item.Properties().stacksTo(1));

    public static final DeferredItem<com.moakiee.pigmeecraft.workstation.PigmeeRemoteControlItem> PIGMEE_REMOTE_CONTROL =
            ITEMS.registerItem("pigmee_remote_control",
                    com.moakiee.pigmeecraft.workstation.PigmeeRemoteControlItem::new);

    public static final DeferredItem<ResearchNoteItem> RESEARCH_NOTE =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ITEMS.registerItem(
                    "research_note", ResearchNoteItem::new, () -> new Item.Properties().stacksTo(16)) : null;

    public static final DeferredItem<Item> CHARRED_RITUAL_FRAGMENT =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ITEMS.registerSimpleItem("charred_ritual_fragment") : null;
}
