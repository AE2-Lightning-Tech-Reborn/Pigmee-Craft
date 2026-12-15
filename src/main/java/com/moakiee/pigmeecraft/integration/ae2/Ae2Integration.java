package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;
import appeng.api.AECapabilities;
import appeng.api.networking.IInWorldGridNodeHost;
import appeng.blockentity.AEBaseBlockEntity;

import com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeePatternProviderBlockEntity;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/** Loaded only when AE2 is installed. */
public final class Ae2Integration {
    public static void initialize(IEventBus bus) {
        Ae2Blocks.PIGMEE_MENTALMATH_UNIT.getId();
        Ae2Items.PIGMEE_STORAGE_CELL.getId();
        Ae2BlockEntities.PIGMEE_MENTALMATH_UNIT.getId();
        Ae2MenuTypes.PIGMEE_SYNTHESIS_STATION.getId();
        bus.addListener(Ae2Integration::capabilities);
        bus.addListener(Ae2Integration::setup);
    }
    public static void creativeItems(net.minecraft.world.item.CreativeModeTab.Output output) {
        if (PigmeeCompat.hasLightningTech()) output.accept(Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER);
        output.accept(Ae2Blocks.PIGMEE_MENTALMATH_UNIT);
        if (PigmeeCompat.hasExactCpu()) output.accept(Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT);
        output.accept(Ae2Blocks.PIGMEE_PATTERN_PROVIDER);
        output.accept(Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER);
        output.accept(Ae2Blocks.PIGMEE_SYNTHESIS_STATION);
        output.accept(Ae2Items.PIGMEE_ITEM_CELL_HOUSING);
        output.accept(Ae2Items.PIGMEE_STORAGE_COMPONENT);
        output.accept(Ae2Items.PIGMEE_STORAGE_CELL);
        output.accept(Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL);
    }
    public static void network(net.neoforged.neoforge.network.registration.PayloadRegistrar registrar) {
        registrar.playToClient(com.moakiee.pigmeecraft.network.PigmeeAssemblerAnimationPacket.TYPE,
                com.moakiee.pigmeecraft.network.PigmeeAssemblerAnimationPacket.STREAM_CODEC,
                com.moakiee.pigmeecraft.network.PigmeeAssemblerAnimationPacket::handle);
    }
    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK,
                Ae2BlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get(),
                (blockEntity, side) -> blockEntity.getExposedItemHandler(side));
        if (PigmeeCompat.hasExactCpu()) {
            event.registerBlockEntity(AECapabilities.ME_STORAGE,
                    com.moakiee.pigmeecraft.registry.PigmeeBlockEntities.PIGMEE_BANK.get(),
                    (bank, side) -> new MentalmathBankStorage(bank));
            event.registerBlockEntity(AECapabilities.IN_WORLD_GRID_NODE_HOST, Ae2BlockEntities.BIG_PIGMEE_MENTALMATH_UNIT.get(),
                    (blockEntity, context) -> (IInWorldGridNodeHost) blockEntity);
        }
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                Ae2BlockEntities.PIGMEE_MENTALMATH_UNIT.get(),
                (blockEntity, context) -> (IInWorldGridNodeHost) blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                Ae2BlockEntities.PIGMEE_PATTERN_PROVIDER.get(),
                (blockEntity, context) -> (IInWorldGridNodeHost) blockEntity);
        event.registerBlockEntity(
                AECapabilities.IN_WORLD_GRID_NODE_HOST,
                Ae2BlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get(),
                (blockEntity, context) -> (IInWorldGridNodeHost) blockEntity);
        event.registerBlockEntity(
                AECapabilities.CRAFTING_MACHINE,
                Ae2BlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get(),
                (blockEntity, context) -> blockEntity);
        event.registerBlockEntity(
                AECapabilities.GENERIC_INTERNAL_INV,
                Ae2BlockEntities.PIGMEE_PATTERN_PROVIDER.get(),
                (blockEntity, context) -> blockEntity.getReturnInventory());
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
