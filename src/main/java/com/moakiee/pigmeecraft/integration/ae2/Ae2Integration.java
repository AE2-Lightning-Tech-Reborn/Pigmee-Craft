package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.blockentity.AEBaseBlockEntity;

import com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeePatternProviderBlockEntity;

import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

/** Loaded only when AE2 is installed. */
public final class Ae2Integration {
    public static void initialize(IEventBus bus) {
        Ae2Blocks.PIGMEE_MENTALMATH_UNIT.getId();
        Ae2Items.PIGMEE_STORAGE_CELL.getId();
        Ae2BlockEntities.PIGMEE_MENTALMATH_UNIT.getId();
        Ae2MenuTypes.PIGMEE_SYNTHESIS_STATION.getId();
        bus.addListener(Ae2Integration::setup);
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addGenericListener(
                net.minecraft.world.level.block.entity.BlockEntity.class, MentalmathBankStorage::attach);
    }
    public static void creativeItems(net.minecraft.world.item.CreativeModeTab.Output output) {
        if (PigmeeCompat.hasLightningTech()) output.accept(Ae2Items.PIGMEE_CRYSTAL_CATALYZER.get());
        output.accept(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get().asItem());
        if (PigmeeCompat.hasExactCpu()) output.accept(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get().asItem());
        output.accept(Ae2Blocks.PIGMEE_PATTERN_PROVIDER.get().asItem());
        output.accept(Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get().asItem());
        output.accept(Ae2Blocks.PIGMEE_SYNTHESIS_STATION.get().asItem());
        output.accept(Ae2Items.PIGMEE_ITEM_CELL_HOUSING.get());
        output.accept(Ae2Items.PIGMEE_STORAGE_COMPONENT.get());
        output.accept(Ae2Items.PIGMEE_STORAGE_CELL.get());
        output.accept(Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.get());
    }
    private static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            appeng.api.networking.GridServices.register(AdvancedPigmeeCellService.class, AdvancedPigmeeCellService.class);
            if (PigmeeCompat.hasLightningTech()) LightningTechIntegration.setup();
            else ((com.moakiee.pigmeecraft.block.StandalonePigmeeMentalmathUnitBlock)
                    Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get()).initialize();
            var pigmeePatternProviderBlock = Ae2Blocks.PIGMEE_PATTERN_PROVIDER.get();
            var pigmeePatternProviderBeType =
                    Ae2BlockEntities.PIGMEE_PATTERN_PROVIDER.get();
            pigmeePatternProviderBlock.setBlockEntity(
                    PigmeePatternProviderBlockEntity.class,
                    pigmeePatternProviderBeType,
                    null,
                    PigmeePatternProviderBlockEntity::serverTick);
            var pigmeeStationBlock = Ae2Blocks.PIGMEE_SYNTHESIS_STATION.get();
            var pigmeeStationType = Ae2BlockEntities.PIGMEE_SYNTHESIS_STATION.get();
            pigmeeStationBlock.setBlockEntity(
                    com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity
                            .class,
                    pigmeeStationType,
                    null,
                    null);
            AEBaseBlockEntity.registerBlockEntityItem(
                    pigmeeStationType, pigmeeStationBlock.asItem());
            var pigmeeAssemblerBlock = Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get();
            var pigmeeAssemblerBeType =
                    Ae2BlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get();
            pigmeeAssemblerBlock.setBlockEntity(
                    PigmeeMolecularAssemblerBlockEntity.class,
                    pigmeeAssemblerBeType,
                    null,
                    null);
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                    pigmeePatternProviderBeType, pigmeePatternProviderBlock.asItem());
            appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(
                    pigmeeAssemblerBeType, pigmeeAssemblerBlock.asItem());
        });
    }
}
