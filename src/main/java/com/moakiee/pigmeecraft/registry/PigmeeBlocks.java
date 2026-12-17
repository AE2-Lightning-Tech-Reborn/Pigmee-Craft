package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.PigmeeCraft;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeBlocks {
    public interface TooltipBlock {
        void appendBlockTooltip(ItemStack stack, Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag);
    }

    public static final DeferredRegister.Blocks BLOCKS =
            DeferredRegister.createBlocks(PigmeeCraft.MODID);
    private static final ThreadLocal<ResourceKey<Block>> CONSTRUCTING_BLOCK = new ThreadLocal<>();

    public static BlockBehaviour.Properties registeredProperties(BlockBehaviour.Properties properties) {
        var key = CONSTRUCTING_BLOCK.get();
        if (key == null) throw new IllegalStateException("Block constructed outside PigmeeBlocks registration");
        return properties.setId(key);
    }

    public static <T extends Block> DeferredBlock<T> registerBareBlock(String name, Supplier<T> factory) {
        return BLOCKS.register(name, () -> {
            var key = ResourceKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(PigmeeCraft.MODID, name));
            CONSTRUCTING_BLOCK.set(key);
            try { return factory.get(); }
            finally { CONSTRUCTING_BLOCK.remove(); }
        });
    }

    public static final DeferredBlock<com.moakiee.pigmeecraft.block.PigmeeBankBlock> PIGMEE_BANK =
            registerBlock("pigmee_bank", com.moakiee.pigmeecraft.block.PigmeeBankBlock::new);

    public static final DeferredBlock<com.moakiee.pigmeecraft.block.PigmeeTankBlock> PIGMEE_TANK =
            registerBlock("pigmee_tank", com.moakiee.pigmeecraft.block.PigmeeTankBlock::new);

    public static final DeferredBlock<com.moakiee.pigmeecraft.block.PigmeeDimensionBlock> PIGMEE_ODD_DIMENSION =
            registerBlock("pigmee_odd_dimension", () -> new com.moakiee.pigmeecraft.block.PigmeeDimensionBlock(false));

    public static final DeferredBlock<com.moakiee.pigmeecraft.block.PigmeeDimensionBlock> PIGMEE_EVEN_DIMENSION =
            registerBlock("pigmee_even_dimension", () -> new com.moakiee.pigmeecraft.block.PigmeeDimensionBlock(true));

    public static final DeferredBlock<com.moakiee.pigmeecraft.block.PigmeeDimensionBlock> PIGMEE_CUSTOM_DIMENSION =
            registerBlock("pigmee_custom_dimension", () -> new com.moakiee.pigmeecraft.block.PigmeeDimensionBlock(
                    com.moakiee.pigmeecraft.dimension.PigmeeDimensionKind.CUSTOM));

    public static final DeferredBlock<com.moakiee.pigmeecraft.block.PigmeeDimensionReturnBlock> PIGMEE_DIMENSION_RETURN =
            registerBareBlock("pigmee_dimension_return", com.moakiee.pigmeecraft.block.PigmeeDimensionReturnBlock::new);

    public static final DeferredBlock<Block> PIGMEE_BUILDING_BLOCK =
            registerBlock("pigmee_building_block", () -> new Block(registeredProperties(buildingProperties(MapColor.COLOR_PINK))));

    public static final Map<DyeColor, DeferredBlock<Block>>
            PIGMEE_BUILDING_PANELS = registerPigmeePanels(false);

    public static final Map<DyeColor, DeferredBlock<Block>>
            PIGMEE_FRAMED_BUILDING_PANELS = registerPigmeePanels(true);

    public static final DeferredBlock<SlabBlock> PIGMEE_BUILDING_SLAB =
            registerBlock(
                    "pigmee_building_slab", () -> new SlabBlock(registeredProperties(buildingProperties(MapColor.COLOR_PINK))));

    public static final Map<DyeColor, DeferredBlock<SlabBlock>>
            PIGMEE_BUILDING_SLABS = registerPigmeeSlabs(false);

    public static final Map<DyeColor, DeferredBlock<SlabBlock>>
            PIGMEE_FRAMED_BUILDING_SLABS = registerPigmeeSlabs(true);

    private static Map<DyeColor, DeferredBlock<SlabBlock>> registerPigmeeSlabs(
            boolean framed) {
        var slabs = new EnumMap<DyeColor, DeferredBlock<SlabBlock>>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            String name =
                    color.getName()
                            + (framed ? "_pigmee_framed_building_slab" : "_pigmee_building_slab");
            slabs.put(
                    color,
                    registerBlock(name, () -> new SlabBlock(registeredProperties(buildingProperties(color.getMapColor())))));
        }
        return Collections.unmodifiableMap(slabs);
    }

    private static Map<DyeColor, DeferredBlock<Block>> registerPigmeePanels(
            boolean framed) {
        var panels = new EnumMap<DyeColor, DeferredBlock<Block>>(DyeColor.class);
        for (DyeColor color : DyeColor.values()) {
            String name =
                    color.getName()
                            + (framed ? "_pigmee_framed_building_panel" : "_pigmee_building_panel");
            panels.put(
                    color, registerBlock(name, () -> new Block(registeredProperties(buildingProperties(color.getMapColor())))));
        }
        return Collections.unmodifiableMap(panels);
    }

    private static BlockBehaviour.Properties buildingProperties(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).strength(1.5F, 6.0F).sound(SoundType.STONE)
                .requiresCorrectToolForDrops();
    }

    public static <T extends Block> DeferredBlock<T> registerBlock(
            String name, Supplier<T> factory) {
        var block = registerBareBlock(name, factory);
        PigmeeItems.ITEMS.register(name, id -> new BlockItem(block.get(),
                PigmeeItems.registeredProperties(new Item.Properties(), id).useBlockDescriptionPrefix()) {
            @Override
            @SuppressWarnings("deprecation")
            public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                    Consumer<Component> tooltip, TooltipFlag flag) {
                super.appendHoverText(stack, context, display, tooltip, flag);
                if (getBlock() instanceof TooltipBlock tooltipBlock) {
                    tooltipBlock.appendBlockTooltip(stack, context, tooltip, flag);
                }
            }
        });
        return block;
    }
}
