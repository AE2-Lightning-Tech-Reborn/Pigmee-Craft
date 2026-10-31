package com.moakiee.pigmeetech;

import appeng.api.AECapabilities;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.blockentity.AEBaseBlockEntity;

import com.moakiee.ae2lt.api.cell.MysteriousCellRewards;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.ae2lt.registry.ModBlockEntities;
import com.moakiee.ae2lt.registry.ModFumos;
import com.moakiee.pigmeetech.blockentity.PigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeetech.blockentity.PigmeeMolecularAssemblerBlockEntity;
import com.moakiee.pigmeetech.blockentity.PigmeePatternProviderBlockEntity;
import com.moakiee.pigmeetech.config.PigmeeCommonConfig;
import com.moakiee.pigmeetech.registry.*;
import com.moakiee.pigmeetech.registry.PigmeeBlockEntities;
import com.moakiee.pigmeetech.registry.PigmeeBlocks;
import com.moakiee.pigmeetech.registry.PigmeeEntities;
import com.moakiee.pigmeetech.registry.PigmeeFumos;
import com.moakiee.pigmeetech.registry.PigmeeItems;
import com.moakiee.pigmeetech.registry.PigmeeMenuTypes;
import com.moakiee.pigmeetech.registry.PigmeeRecipeTypes;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(PigmeeTech.MODID)
public final class PigmeeTech {
    public static final String MODID = "pigmeetech";
    // New content belongs to pigmeetech; LegacyPigmeeIds remaps the old LT entries.
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> PIGMEE_TAB =
            CREATIVE_MODE_TABS.register(
                    "pigmee",
                    () ->
                            CreativeModeTab.builder()
                                    .title(Component.translatable("itemGroup.pigmeetech"))
                                    .icon(
                                            () ->
                                                    ModFumos.PIGMEE_FUMO_ITEM
                                                            .get()
                                                            .getDefaultInstance())
                                    .displayItems(
                                            (parameters, output) -> {
                                                output.accept(ModFumos.PIGMEE_FUMO_ITEM.get());
                                                output.accept(PigmeeItems.WOODEN_PIGMEE_WINGS.get());
                                                output.accept(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get());
                                                output.accept(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get());
                                                output.accept(
                                                        PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get());
                                                output.accept(PigmeeItems.DYE_BASE);
                                                output.accept(
                                                        PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM
                                                                .get());
                                                output.accept(
                                                        PigmeeBlocks.PIGMEE_CRYSTAL_CATALYZER);
                                                output.accept(PigmeeBlocks.PIGMEE_MENTALMATH_UNIT);
                                                output.accept(PigmeeBlocks.PIGMEE_BANK);
                                                output.accept(PigmeeBlocks.PIGMEE_TANK);
                                                output.accept(PigmeeBlocks.PIGMEE_PATTERN_PROVIDER);
                                                output.accept(
                                                        PigmeeBlocks.PIGMEE_MOLECULAR_ASSEMBLER);
                                                output.accept(
                                                        PigmeeBlocks.PIGMEE_SYNTHESIS_STATION);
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
                                                output.accept(PigmeeItems.PIGMEE_CORE);
                                                output.accept(PigmeeItems.PIGMEE_ITEM_CELL_HOUSING);
                                                output.accept(PigmeeItems.PIGMEE_STORAGE_COMPONENT);
                                                output.accept(PigmeeItems.PIGMEE_STORAGE_CELL);
                                            })
                                    .build());

    public static net.minecraft.resources.ResourceLocation id(String path) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public PigmeeTech(IEventBus bus, ModContainer container) {
        com.moakiee.pigmeetech.config.PigmeeConfigMigration.runIfNeeded();
        PigmeeFumos.register();
        com.moakiee.pigmeetech.migration.LegacyPigmeeIds.registerAliases();
        PigmeeBlocks.BLOCKS.register(bus);
        PigmeeItems.ITEMS.register(bus);
        PigmeeBlockEntities.BLOCK_ENTITY_TYPES.register(bus);
        PigmeeEntities.ENTITY_TYPES.register(bus);
        PigmeeMenuTypes.MENU_TYPES.register(bus);
        PigmeeRecipeTypes.RECIPE_SERIALIZERS.register(bus);
        CREATIVE_MODE_TABS.register(bus);
        container.registerConfig(ModConfig.Type.COMMON, PigmeeCommonConfig.SPEC);
        bus.addListener(this::setup);
        bus.addListener(this::capabilities);
        bus.addListener(this::extendFumoBlocks);
    }

    private void extendFumoBlocks(BlockEntityTypeAddBlocksEvent event) {
        event.modify(
                ModBlockEntities.FUMO.get(),
                PigmeeFumos.FLYING_PIGMEE_FUMO.get(),
                PigmeeFumos.WINGED_PIGMEE_FUMO.get(),
                PigmeeFumos.RAINBOW_PIGMEE_FUMO.get(),
                PigmeeFumos.CREATIVE_PIGMEE_FUMO.get(),
                PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get());
    }

    private void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, PigmeeBlockEntities.PIGMEE_TANK.get(),
                (blockEntity, side) -> blockEntity);
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                PigmeeBlockEntities.PIGMEE_CRYSTAL_CATALYZER.get(),
                (blockEntity, side) -> blockEntity.getAutomationInventory());
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                PigmeeBlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get(),
                (blockEntity, side) -> blockEntity.getExposedItemHandler(side));
        event.registerBlockEntity(
                Capabilities.FluidHandler.BLOCK,
                PigmeeBlockEntities.PIGMEE_CRYSTAL_CATALYZER.get(),
                (blockEntity, side) -> blockEntity.getFluidHandlerCapability(side));
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                PigmeeBlockEntities.PIGMEE_MENTALMATH_UNIT.get(),
                (blockEntity, context) -> (IInWorldGridNodeHost) blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                PigmeeBlockEntities.PIGMEE_PATTERN_PROVIDER.get(),
                (blockEntity, context) -> (IInWorldGridNodeHost) blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                PigmeeBlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get(),
                (blockEntity, context) -> (IInWorldGridNodeHost) blockEntity);
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                PigmeeBlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                PigmeeBlockEntities.PIGMEE_PATTERN_PROVIDER.get(),
                (blockEntity, context) -> blockEntity.getReturnInventory());
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(
                () -> {
                    MysteriousCellRewards.registerRareReward(
                            new MysteriousCellRewards.Reward(
                                    "research_note",
                                    PigmeeCommonConfig::easterEggWeight,
                                    () -> PigmeeItems.RESEARCH_NOTE.toStack()));
                    var pigmeeCrystalCatalyzerBlock = PigmeeBlocks.PIGMEE_CRYSTAL_CATALYZER.get();
                    var pigmeeCrystalCatalyzerBeType =
                            PigmeeBlockEntities.PIGMEE_CRYSTAL_CATALYZER.get();
                    pigmeeCrystalCatalyzerBlock.setBlockEntity(
                            CrystalCatalyzerBlockEntity.class,
                            pigmeeCrystalCatalyzerBeType,
                            null,
                            CrystalCatalyzerBlockEntity::serverTick);
                    var pigmeeMentalmathUnitBlock = PigmeeBlocks.PIGMEE_MENTALMATH_UNIT.get();
                    var pigmeeMentalmathUnitBeType =
                            PigmeeBlockEntities.PIGMEE_MENTALMATH_UNIT.get();
                    pigmeeMentalmathUnitBlock.setBlockEntity(
                            PigmeeMentalmathUnitBlockEntity.class,
                            pigmeeMentalmathUnitBeType,
                            null,
                            null);
                    var pigmeePatternProviderBlock = PigmeeBlocks.PIGMEE_PATTERN_PROVIDER.get();
                    var pigmeePatternProviderBeType =
                            PigmeeBlockEntities.PIGMEE_PATTERN_PROVIDER.get();
                    pigmeePatternProviderBlock.setBlockEntity(
                            PigmeePatternProviderBlockEntity.class,
                            pigmeePatternProviderBeType,
                            null,
                            PigmeePatternProviderBlockEntity::serverTick);
                    var pigmeeStationBlock = PigmeeBlocks.PIGMEE_SYNTHESIS_STATION.get();
                    var pigmeeStationType = PigmeeBlockEntities.PIGMEE_SYNTHESIS_STATION.get();
                    pigmeeStationBlock.setBlockEntity(
                            com.moakiee.pigmeetech.blockentity.PigmeeSynthesisStationBlockEntity
                                    .class,
                            pigmeeStationType,
                            null,
                            null);
                    AEBaseBlockEntity.registerBlockEntityItem(
                            pigmeeStationType, pigmeeStationBlock.asItem());
                    var pigmeeAssemblerBlock = PigmeeBlocks.PIGMEE_MOLECULAR_ASSEMBLER.get();
                    var pigmeeAssemblerBeType =
                            PigmeeBlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get();
                    pigmeeAssemblerBlock.setBlockEntity(
                            PigmeeMolecularAssemblerBlockEntity.class,
                            pigmeeAssemblerBeType,
                            null,
                            null);
                    appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                            pigmeeMentalmathUnitBeType, pigmeeMentalmathUnitBlock.asItem());
                    appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                            pigmeePatternProviderBeType, pigmeePatternProviderBlock.asItem());
                    appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                            pigmeeAssemblerBeType, pigmeeAssemblerBlock.asItem());
                    appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                            pigmeeCrystalCatalyzerBeType, pigmeeCrystalCatalyzerBlock.asItem());
                });
    }
}
