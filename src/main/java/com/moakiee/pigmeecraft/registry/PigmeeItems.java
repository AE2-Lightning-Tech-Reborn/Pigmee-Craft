package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.item.HoneyGlazedCarrotItem;
import com.moakiee.pigmeecraft.item.PigmeeCoreItem;
import com.moakiee.pigmeecraft.item.ResearchNoteItem;
import com.moakiee.pigmeecraft.item.WoodenPigmeeWingsItem;

import net.minecraft.world.item.Item;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

public final class PigmeeItems {
    public static final DeferredRegister<Item> ITEMS =
            DeferredRegister.create(ForgeRegistries.ITEMS, com.moakiee.pigmeecraft.PigmeeCraft.MODID);

    public static final RegistryObject<HoneyGlazedCarrotItem> HONEY_GLAZED_CARROT =
            ITEMS.register("honey_glazed_carrot", () -> new HoneyGlazedCarrotItem(new Item.Properties()));

    public static final RegistryObject<Item> DYE_BASE =
            ITEMS.register("dye_base", () -> new Item(new Item.Properties()));

    public static final RegistryObject<WoodenPigmeeWingsItem> WOODEN_PIGMEE_WINGS =
            ITEMS.register("wooden_pigmee_wings", () -> new WoodenPigmeeWingsItem(new Item.Properties()));

    public static final RegistryObject<PigmeeCoreItem> PIGMEE_CORE =
            ITEMS.register(
                    "pigmee_core", () -> new PigmeeCoreItem(new Item.Properties().stacksTo(1)));

    public static final RegistryObject<com.moakiee.pigmeecraft.workstation.PigmeeRemoteControlItem> PIGMEE_REMOTE_CONTROL =
            com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()
                    ? ITEMS.register("pigmee_remote_control",
                            () -> new com.moakiee.pigmeecraft.workstation.PigmeeRemoteControlItem(new Item.Properties()))
                    : null;

    public static final RegistryObject<com.moakiee.pigmeecraft.workstation.PigmeeCarrierItem> PIGMEE_CARRIER =
            com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()
                    ? ITEMS.register("pigmee_carrier",
                            () -> new com.moakiee.pigmeecraft.workstation.PigmeeCarrierItem(new Item.Properties()))
                    : null;

    public static final RegistryObject<ResearchNoteItem> RESEARCH_NOTE =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ITEMS.register(
                    "research_note", () -> new ResearchNoteItem(new Item.Properties().stacksTo(16))) : null;

    public static final RegistryObject<Item> CHARRED_RITUAL_FRAGMENT =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ITEMS.register(
                    "charred_ritual_fragment", () -> new Item(new Item.Properties())) : null;
}
