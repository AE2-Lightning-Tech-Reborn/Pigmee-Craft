package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.item.HoneyGlazedCarrotItem;
import com.moakiee.pigmeecraft.item.PigmeeCoreItem;
import com.moakiee.pigmeecraft.item.ResearchNoteItem;
import com.moakiee.pigmeecraft.item.WoodenPigmeeWingsItem;

import net.minecraft.world.item.Item;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeItems {
    public static final DeferredRegister.Items ITEMS =
            DeferredRegister.createItems(com.moakiee.pigmeecraft.PigmeeCraft.MODID);

    public static final DeferredItem<Item> DYE_BASE = ITEMS.registerSimpleItem("dye_base");

    public static final DeferredItem<HoneyGlazedCarrotItem> HONEY_GLAZED_CARROT =
            ITEMS.registerItem("honey_glazed_carrot", HoneyGlazedCarrotItem::new);

    public static final DeferredItem<WoodenPigmeeWingsItem> WOODEN_PIGMEE_WINGS =
            ITEMS.registerItem("wooden_pigmee_wings", WoodenPigmeeWingsItem::new);

    public static final DeferredItem<PigmeeCoreItem> PIGMEE_CORE =
            ITEMS.registerItem(
                    "pigmee_core", PigmeeCoreItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredItem<com.moakiee.pigmeecraft.workstation.PigmeeRemoteControlItem> PIGMEE_REMOTE_CONTROL =
            com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()
                    ? ITEMS.registerItem("pigmee_remote_control",
                            com.moakiee.pigmeecraft.workstation.PigmeeRemoteControlItem::new,
                            new Item.Properties())
                    : null;

    public static final DeferredItem<com.moakiee.pigmeecraft.workstation.PigmeeCarrierItem> PIGMEE_CARRIER =
            com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()
                    ? ITEMS.registerItem("pigmee_carrier",
                            com.moakiee.pigmeecraft.workstation.PigmeeCarrierItem::new)
                    : null;

    public static final DeferredItem<ResearchNoteItem> RESEARCH_NOTE =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ITEMS.registerItem(
                    "research_note", ResearchNoteItem::new, new Item.Properties().stacksTo(16)) : null;

    public static final DeferredItem<Item> CHARRED_RITUAL_FRAGMENT =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ITEMS.registerSimpleItem("charred_ritual_fragment", new Item.Properties()) : null;
}
