package com.moakiee.pigmeecraft;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;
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
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(PigmeeCraft.MODID)
public final class PigmeeCraft {
    public static final String MODID = "pigmeecraft";
    // New content belongs to pigmeecraft; LegacyPigmeeIds remaps the old LT entries.
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> PIGMEE_TAB =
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
                                                if (net.neoforged.fml.ModList.get().isLoaded("guideme"))
                                                    output.accept(com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideIntegration.createGuideItem());
                                                output.accept(PigmeeFumos.PIGMEE_FUMO_ITEM.get());
                                                if (PigmeeItems.PIGMEE_REMOTE_CONTROL != null) {
                                                    output.accept(PigmeeItems.PIGMEE_REMOTE_CONTROL);
                                                }
                                                if (PigmeeItems.PIGMEE_CARRIER != null) {
                                                    output.accept(PigmeeItems.PIGMEE_CARRIER);
                                                }
                                                output.accept(PigmeeItems.HONEY_GLAZED_CARROT.get());
                                                output.accept(PigmeeFumos.HAKIMI_FUMO_ITEM.get());
                                                output.accept(com.moakiee.pigmeecraft.firework.PigmeeFireworks.displayStar());
                                                output.accept(PigmeeItems.WOODEN_PIGMEE_WINGS.get());
                                                output.accept(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get());
                                                output.accept(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get());
                                                output.accept(
                                                        PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get());
                                                output.accept(PigmeeItems.DYE_BASE);
                                                output.accept(
                                                        PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM
                                                                .get());

                                                output.accept(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get());
                                                com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.addCreativeItems(output);
                                                com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.addCreativeItems(output);
                                                output.accept(PigmeeBlocks.PIGMEE_BANK);
                                                output.accept(PigmeeBlocks.PIGMEE_TANK);
                                                output.accept(PigmeeBlocks.PIGMEE_ODD_DIMENSION);
                                                output.accept(PigmeeBlocks.PIGMEE_EVEN_DIMENSION);
                                                output.accept(PigmeeBlocks.PIGMEE_CUSTOM_DIMENSION);
                                                if (PigmeeCompat.hasCreate())
                                                    output.accept(com.moakiee.pigmeecraft.integration.create.CreateIntegration.RUNNING_WHEEL_ITEM.get());
                                                output.accept(PigmeeBlocks.PIGMEE_BUILDING_BLOCK);
                                                output.accept(PigmeeBlocks.PIGMEE_BUILDING_SLAB);
                                                for (var color :
                                                        net.minecraft.world.item.DyeColor
                                                                .values()) {
                                                    output.accept(
                                                            PigmeeBlocks.PIGMEE_BUILDING_PANELS.get(
                                                                    color));
                                                    output.accept(
                                                            PigmeeBlocks
                                                                    .PIGMEE_FRAMED_BUILDING_PANELS
                                                                    .get(color));
                                                    output.accept(
                                                            PigmeeBlocks.PIGMEE_BUILDING_SLABS.get(
                                                                    color));
                                                    output.accept(
                                                            PigmeeBlocks
                                                                    .PIGMEE_FRAMED_BUILDING_SLABS
                                                                    .get(color));
                                                }
                                                if (PigmeeCompat.hasAe2()) com.moakiee.pigmeecraft.integration.ae2.Ae2Integration.creativeItems(output);
                                                output.accept(PigmeeItems.PIGMEE_CORE);
                                                if (net.neoforged.fml.ModList.get().isLoaded("productivebees")) {
                                                    com.moakiee.pigmeecraft.integration.productivebees.PigBeeIntegration.addCreativeItems(output);
                                                }
                                            })
                                    .build());

    public static net.minecraft.resources.ResourceLocation id(String path) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public PigmeeCraft(IEventBus bus, ModContainer container) {
        com.moakiee.pigmeecraft.config.PigmeeConfigMigration.runIfNeeded();
        PigmeeFumos.register();
        com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.register(bus);
        com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.register(bus);
        if (PigmeeCompat.hasCreate())
            com.moakiee.pigmeecraft.integration.create.CreateIntegration.register(bus);
        if (PigmeeCompat.hasAe2()) com.moakiee.pigmeecraft.integration.ae2.Ae2Integration.initialize(bus);
        com.moakiee.pigmeecraft.migration.LegacyPigmeeIds.registerAliases();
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
        container.registerConfig(ModConfig.Type.COMMON, PigmeeCommonConfig.SPEC);
        container.registerConfig(ModConfig.Type.CLIENT, com.moakiee.pigmeecraft.config.PigmeeClientConfig.SPEC);
        bus.addListener(this::capabilities);
        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
            bus.addListener(com.moakiee.pigmeecraft.workstation.PigmeeChunkTickets::register);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(
                    com.moakiee.pigmeecraft.workstation.PigmeeWorkstationRuntime.class);
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.register(
                    com.moakiee.pigmeecraft.workstation.PigmeeOverloadProtection.class);
        }
        if (PigmeeCompat.hasLightningTech()) LightningTechIntegration.registerEvents();
    }

    private void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PigmeeBlockEntities.PIGMEE_TANK.get(),
                (blockEntity, side) -> blockEntity);
        if (PigmeeCompat.hasLightningTech()) LightningTechIntegration.capabilities(event);
    }
}
