package com.moakiee.pigmeecraft.registry;


import com.moakiee.pigmeecraft.block.PigmeeBuildingBlock;
import com.moakiee.pigmeecraft.block.PigmeeBuildingPanelBlock;
import com.moakiee.pigmeecraft.block.PigmeeBuildingSlabBlock;
import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;
import com.moakiee.pigmeecraft.block.StandalonePigmeeMentalmathUnitBlock;
import com.moakiee.pigmeecraft.block.PigmeeMolecularAssemblerBlock;
import com.moakiee.pigmeecraft.block.PigmeePatternProviderBlock;
import com.moakiee.pigmeecraft.block.PigmeeSynthesisStationBlock;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

public final class PigmeeBlocks {
    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(com.moakiee.pigmeecraft.PigmeeCraft.MODID);

    public static final DeferredBlock<com.moakiee.pigmeecraft.block.PigmeeBankBlock> PIGMEE_BANK =
            registerBlock("pigmee_bank", com.moakiee.pigmeecraft.block.PigmeeBankBlock::new);

    public static final DeferredBlock<com.moakiee.pigmeecraft.block.PigmeeTankBlock> PIGMEE_TANK =
            registerBlock("pigmee_tank", com.moakiee.pigmeecraft.block.PigmeeTankBlock::new);

    public static final DeferredBlock<PigmeeBuildingBlock> PIGMEE_BUILDING_BLOCK =
            registerBlock("pigmee_building_block", PigmeeBuildingBlock::new);

    public static final Map<DyeColor, DeferredBlock<PigmeeBuildingPanelBlock>>
            PIGMEE_BUILDING_PANELS = registerPigmeePanels(false);

    public static final Map<DyeColor, DeferredBlock<PigmeeBuildingPanelBlock>>
            PIGMEE_FRAMED_BUILDING_PANELS = registerPigmeePanels(true);

    public static final DeferredBlock<PigmeeBuildingSlabBlock> PIGMEE_BUILDING_SLAB =
            registerBlock(
                    "pigmee_building_slab", () -> new PigmeeBuildingSlabBlock(MapColor.COLOR_PINK));

    public static final Map<DyeColor, DeferredBlock<PigmeeBuildingSlabBlock>>
            PIGMEE_BUILDING_SLABS = registerPigmeeSlabs(false);

    public static final Map<DyeColor, DeferredBlock<PigmeeBuildingSlabBlock>>
            PIGMEE_FRAMED_BUILDING_SLABS = registerPigmeeSlabs(true);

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

    private static Map<DyeColor, DeferredBlock<PigmeeBuildingSlabBlock>> registerPigmeeSlabs(
            boolean framed) {
        var slabs = new EnumMap<DyeColor, DeferredBlock<PigmeeBuildingSlabBlock>>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            String name =
                    color.getName()
                            + (framed ? "_pigmee_framed_building_slab" : "_pigmee_building_slab");
            slabs.put(
                    color,
                    registerBlock(name, () -> new PigmeeBuildingSlabBlock(color.getMapColor())));
        }
        return Collections.unmodifiableMap(slabs);
    }

    private static Map<DyeColor, DeferredBlock<PigmeeBuildingPanelBlock>> registerPigmeePanels(
            boolean framed) {
        var panels = new EnumMap<DyeColor, DeferredBlock<PigmeeBuildingPanelBlock>>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            String name =
                    color.getName()
                            + (framed ? "_pigmee_framed_building_panel" : "_pigmee_building_panel");
            panels.put(
                    color, registerBlock(name, () -> new PigmeeBuildingPanelBlock(color, framed)));
        }
        return Collections.unmodifiableMap(panels);
    }

    private static <T extends Block> DeferredBlock<T> registerBlock(
            String name, Supplier<T> factory) {
        var block = BLOCKS.register(name, factory);
        PigmeeItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }
}
