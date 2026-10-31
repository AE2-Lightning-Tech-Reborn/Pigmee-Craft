package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.registry.*;

import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;
import com.moakiee.pigmeecraft.block.StandalonePigmeeMentalmathUnitBlock;
import com.moakiee.pigmeecraft.block.PigmeeMolecularAssemblerBlock;
import com.moakiee.pigmeecraft.block.PigmeePatternProviderBlock;
import com.moakiee.pigmeecraft.block.PigmeeSynthesisStationBlock;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.registries.DeferredBlock;

import java.util.function.Supplier;

public final class Ae2Blocks {
    public static final DeferredBlock<Block> PIGMEE_CRYSTAL_CATALYZER =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                    ? registerBlock("pigmee_crystal_catalyzer", LightningTechIntegration::createCatalyzerBlock)
                    : null;

    public static final DeferredBlock<appeng.block.AEBaseEntityBlock<?>> PIGMEE_MENTALMATH_UNIT =
            registerBlock("pigmee_mentalmath_unit", () -> com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                    ? LightningTechIntegration.createMentalmathBlock() : new StandalonePigmeeMentalmathUnitBlock());

    public static final DeferredBlock<PigmeePatternProviderBlock> PIGMEE_PATTERN_PROVIDER =
            registerBlock("pigmee_pattern_provider", PigmeePatternProviderBlock::new);

    public static final DeferredBlock<PigmeeMolecularAssemblerBlock> PIGMEE_MOLECULAR_ASSEMBLER =
            registerBlock("pigmee_molecular_assembler", PigmeeMolecularAssemblerBlock::new);

    public static final DeferredBlock<PigmeeSynthesisStationBlock> PIGMEE_SYNTHESIS_STATION =
            registerBlock("pigmee_synthesis_station", PigmeeSynthesisStationBlock::new);

    private static <T extends Block> DeferredBlock<T> registerBlock(String name, Supplier<T> factory) {
        var block = PigmeeBlocks.BLOCKS.register(name, factory);
        PigmeeItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }
}
