package com.moakiee.pigmeecraft;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees;
import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.config.PigmeeClientConfig;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.registry.PigmeeSounds;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import com.moakiee.pigmeecraft.registry.PigmeeEntities;
import com.moakiee.pigmeecraft.registry.PigmeeEffects;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.registry.PigmeeMenuTypes;
import com.moakiee.pigmeecraft.registry.PigmeeRecipeTypes;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;

@Mod(PigmeeCraft.MODID)
public final class PigmeeCraft {
    public static final String MODID = "pigmeecraft";
    // New content belongs to pigmeecraft; LegacyPigmeeIds remaps the old LT entries.
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final RegistryObject<CreativeModeTab> PIGMEE_TAB =
            CREATIVE_MODE_TABS.register(
                    "pigmee",
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("itemGroup.pigmeecraft"))
                                    .icon(
                                            () ->
                                                    PigmeeFumos.PIGMEE_FUMO_ITEM
                                                            .get()
                                                            .getDefaultInstance())
                                    .displayItems(
                                            (parameters, output) -> {
                                                if (net.minecraftforge.fml.ModList.get().isLoaded("guideme"))
                                                    output.accept(com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideIntegration.createGuideItem());
                                                output.accept(PigmeeFumos.PIGMEE_FUMO_ITEM.get());
                                                if (PigmeeItems.PIGMEE_REMOTE_CONTROL != null) {
                                                    output.accept(PigmeeItems.PIGMEE_REMOTE_CONTROL.get());
                                                }
                                                if (PigmeeItems.PIGMEE_CARRIER != null) {
                                                    output.accept(PigmeeItems.PIGMEE_CARRIER.get());
                                                }
                                                output.accept(PigmeeItems.HONEY_GLAZED_CARROT.get());
                                                output.accept(PigmeeFumos.HAKIMI_FUMO_ITEM.get());
                                                AnvilPigmees.addCreativeItems(output);
                                                CataclysmPigmees.addCreativeItems(output);
                                                output.accept(com.moakiee.pigmeecraft.firework.PigmeeFireworks.displayStar());
                                                output.accept(PigmeeItems.WOODEN_PIGMEE_WINGS.get());
                                                output.accept(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get());
                                                output.accept(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get());
                                                output.accept(
                                                        PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get());
                                                output.accept(PigmeeItems.DYE_BASE.get());
                                                output.accept(
                                                        PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM
                                                                .get());

                                                output.accept(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get());
                                                output.accept(PigmeeBlocks.PIGMEE_BANK.get());
                                                output.accept(PigmeeBlocks.PIGMEE_TANK.get());
                                                output.accept(PigmeeBlocks.PIGMEE_ODD_DIMENSION.get());
                                                output.accept(PigmeeBlocks.PIGMEE_EVEN_DIMENSION.get());
                                                output.accept(PigmeeBlocks.PIGMEE_CUSTOM_DIMENSION.get());
                                                if (PigmeeCompat.hasCreate())
                                                    output.accept(com.moakiee.pigmeecraft.integration.create.CreateIntegration.RUNNING_WHEEL_ITEM.get());
                                                output.accept(PigmeeBlocks.PIGMEE_BUILDING_BLOCK.get());
                                                output.accept(PigmeeBlocks.PIGMEE_BUILDING_SLAB.get());
                                                for (var color :
                                                        net.minecraft.world.item.DyeColor
                                                                .values()) {
                                                    output.accept(
                                                            PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(
                                                                    color).get());
                                                    output.accept(
                                                            PigmeeBlocks
                                                                    .PIGMEE_FRAMED_BUILDING_PANELS
                                                                    .get(color).get());
                                                    output.accept(
                                                            PigmeeBlocks.PIGMEE_BUILDING_SLABS.get(
                                                                    color).get());
                                                    output.accept(
                                                            PigmeeBlocks
                                                                    .PIGMEE_FRAMED_BUILDING_SLABS
                                                                    .get(color).get());
                                                }
                                                if (PigmeeCompat.hasAe2()) com.moakiee.pigmeecraft.integration.ae2.Ae2Integration.creativeItems(output);
                                                output.accept(PigmeeItems.PIGMEE_CORE.get());
                                                if (net.minecraftforge.fml.ModList.get().isLoaded("productivebees")) {
                                                    com.moakiee.pigmeecraft.integration.productivebees.PigBeeIntegration.addCreativeItems(output);
                                                }
                                            })
                                    .build());

    public static net.minecraft.resources.ResourceLocation id(String path) {
        return new net.minecraft.resources.ResourceLocation(MODID, path);
    }

    public PigmeeCraft() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        com.moakiee.pigmeecraft.network.PigmeeNetwork.register();
        com.moakiee.pigmeecraft.config.PigmeeConfigMigration.runIfNeeded();
        PigmeeFumos.register();
        AnvilPigmees.register();
        CataclysmPigmees.register();
        if (PigmeeCompat.hasCreate())
            com.moakiee.pigmeecraft.integration.create.CreateIntegration.register(bus);
        if (PigmeeCompat.hasAe2()) com.moakiee.pigmeecraft.integration.ae2.Ae2Integration.initialize(bus);
        com.moakiee.pigmeecraft.migration.LegacyPigmeeIds.registerMissingMappingHandler();
        PigmeeBlocks.BLOCKS.register(bus);
        PigmeeItems.ITEMS.register(bus);
        PigmeeBlockEntities.BLOCK_ENTITY_TYPES.register(bus);
        PigmeeEntities.ENTITY_TYPES.register(bus);
        PigmeeEffects.EFFECTS.register(bus);
        PigmeeSounds.SOUNDS.register(bus);
        PigmeeMenuTypes.MENU_TYPES.register(bus);
        PigmeeRecipeTypes.RECIPE_SERIALIZERS.register(bus);
        com.moakiee.pigmeecraft.dimension.PigmeeDimensions.GENERATORS.register(bus);
        CREATIVE_MODE_TABS.register(bus);
        bus.addListener(com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideResources::addPacks);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, PigmeeCommonConfig.SPEC);
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, PigmeeClientConfig.SPEC);
        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
            bus.addListener((net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent event) ->
                    event.enqueueWork(com.moakiee.pigmeecraft.workstation.PigmeeChunkTickets::register));
            MinecraftForge.EVENT_BUS.register(
                    com.moakiee.pigmeecraft.workstation.PigmeeWorkstationRuntime.class);
            MinecraftForge.EVENT_BUS.register(
                    com.moakiee.pigmeecraft.workstation.PigmeeOverloadProtection.class);
        }
        if (PigmeeCompat.hasLightningTech()) LightningTechIntegration.registerEvents();
    }

}
