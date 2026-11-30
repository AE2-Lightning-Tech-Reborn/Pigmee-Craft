package com.moakiee.pigmeecraft.registry;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;

public final class PigmeeBlocks {
    public static final DeferredRegister<Block> BLOCKS =
            DeferredRegister.create(ForgeRegistries.BLOCKS, com.moakiee.pigmeecraft.PigmeeCraft.MODID);

    public static final RegistryObject<com.moakiee.pigmeecraft.block.PigmeeBankBlock> PIGMEE_BANK =
            registerBlock("pigmee_bank", com.moakiee.pigmeecraft.block.PigmeeBankBlock::new);

    public static final RegistryObject<com.moakiee.pigmeecraft.block.PigmeeTankBlock> PIGMEE_TANK =
            registerBlock("pigmee_tank", com.moakiee.pigmeecraft.block.PigmeeTankBlock::new);

    public static final RegistryObject<com.moakiee.pigmeecraft.block.PigmeeDimensionBlock> PIGMEE_ODD_DIMENSION =
            registerBlock("pigmee_odd_dimension", () -> new com.moakiee.pigmeecraft.block.PigmeeDimensionBlock(false));

    public static final RegistryObject<com.moakiee.pigmeecraft.block.PigmeeDimensionBlock> PIGMEE_EVEN_DIMENSION =
            registerBlock("pigmee_even_dimension", () -> new com.moakiee.pigmeecraft.block.PigmeeDimensionBlock(true));

    public static final RegistryObject<com.moakiee.pigmeecraft.block.PigmeeDimensionBlock> PIGMEE_CUSTOM_DIMENSION =
            registerBlock("pigmee_custom_dimension", () -> new com.moakiee.pigmeecraft.block.PigmeeDimensionBlock(
                    com.moakiee.pigmeecraft.dimension.PigmeeDimensionKind.CUSTOM));

    public static final RegistryObject<com.moakiee.pigmeecraft.block.PigmeeDimensionReturnBlock> PIGMEE_DIMENSION_RETURN =
            BLOCKS.register("pigmee_dimension_return", com.moakiee.pigmeecraft.block.PigmeeDimensionReturnBlock::new);

    public static final RegistryObject<Block> PIGMEE_BUILDING_BLOCK =
            registerBlock("pigmee_building_block", () -> new Block(buildingProperties(MapColor.COLOR_PINK)));

    public static final Map<DyeColor, RegistryObject<Block>>
            PIGMEE_BUILDING_PANELS = registerPigmeePanels(false);

    public static final Map<DyeColor, RegistryObject<Block>>
            PIGMEE_FRAMED_BUILDING_PANELS = registerPigmeePanels(true);

    public static final RegistryObject<SlabBlock> PIGMEE_BUILDING_SLAB =
            registerBlock(
                    "pigmee_building_slab", () -> new SlabBlock(buildingProperties(MapColor.COLOR_PINK)));

    public static final Map<DyeColor, RegistryObject<SlabBlock>>
            PIGMEE_BUILDING_SLABS = registerPigmeeSlabs(false);

    public static final Map<DyeColor, RegistryObject<SlabBlock>>
            PIGMEE_FRAMED_BUILDING_SLABS = registerPigmeeSlabs(true);

    private static Map<DyeColor, RegistryObject<SlabBlock>> registerPigmeeSlabs(
            boolean framed) {
        var slabs = new EnumMap<DyeColor, RegistryObject<SlabBlock>>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            String name =
                    color.getName()
                            + (framed ? "_pigmee_framed_building_slab" : "_pigmee_building_slab");
            slabs.put(
                    color,
                    registerBlock(name, () -> new SlabBlock(buildingProperties(color.getMapColor()))));
        }
        return Collections.unmodifiableMap(slabs);
    }

    private static Map<DyeColor, RegistryObject<Block>> registerPigmeePanels(
            boolean framed) {
        var panels = new EnumMap<DyeColor, RegistryObject<Block>>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            String name =
                    color.getName()
                            + (framed ? "_pigmee_framed_building_panel" : "_pigmee_building_panel");
            panels.put(
                    color, registerBlock(name, () -> new Block(buildingProperties(color.getMapColor()))));
        }
        return Collections.unmodifiableMap(panels);
    }

    private static BlockBehaviour.Properties buildingProperties(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.5F, 6.0F).sound(SoundType.STONE)
                .requiresCorrectToolForDrops();
    }

    public static <T extends Block> RegistryObject<T> registerBlock(
            String name, Supplier<T> factory) {
        var block = BLOCKS.register(name, factory);
        PigmeeItems.ITEMS.register(name, () -> new BlockItem(block.get(), new Item.Properties()));
        return block;
    }
}
