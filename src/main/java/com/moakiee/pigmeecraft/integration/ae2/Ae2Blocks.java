package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;
import com.moakiee.pigmeecraft.block.StandalonePigmeeMentalmathUnitBlock;
import com.moakiee.pigmeecraft.block.PigmeeMolecularAssemblerBlock;
import com.moakiee.pigmeecraft.block.PigmeePatternProviderBlock;
import com.moakiee.pigmeecraft.block.PigmeeSynthesisStationBlock;

import net.minecraft.world.level.block.Block;
import net.minecraftforge.registries.RegistryObject;

import static com.moakiee.pigmeecraft.registry.PigmeeBlocks.registerBlock;

public final class Ae2Blocks {
    public static final RegistryObject<? extends Block> PIGMEE_CRYSTAL_CATALYZER =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                    ? com.moakiee.pigmeecraft.registry.PigmeeBlocks.BLOCKS.register(
                            "pigmee_crystal_catalyzer", LightningTechIntegration::createCatalyzerBlock)
                    : null;

    public static final RegistryObject<appeng.block.AEBaseEntityBlock<?>> PIGMEE_MENTALMATH_UNIT =
            registerBlock("pigmee_mentalmath_unit", () -> com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                    ? LightningTechIntegration.createMentalmathBlock() : new StandalonePigmeeMentalmathUnitBlock());

    public static final RegistryObject<appeng.block.AEBaseEntityBlock<?>> BIG_PIGMEE_MENTALMATH_UNIT =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasExactCpu()
                    ? registerBlock("big_pigmee_mentalmath_unit", LightningTechIntegration::createMentalmathBlock)
                    : null;

    public static final RegistryObject<PigmeePatternProviderBlock> PIGMEE_PATTERN_PROVIDER =
            registerBlock("pigmee_pattern_provider", PigmeePatternProviderBlock::new);

    public static final RegistryObject<PigmeeMolecularAssemblerBlock> PIGMEE_MOLECULAR_ASSEMBLER =
            registerBlock("pigmee_molecular_assembler", PigmeeMolecularAssemblerBlock::new);

    public static final RegistryObject<PigmeeSynthesisStationBlock> PIGMEE_SYNTHESIS_STATION =
            registerBlock("pigmee_synthesis_station", PigmeeSynthesisStationBlock::new);
}
