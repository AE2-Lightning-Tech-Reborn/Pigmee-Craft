package com.moakiee.pigmeecraft.block;

import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.crafting.CraftingUnitBlock;
import appeng.block.crafting.ICraftingUnitType;
import appeng.blockentity.crafting.CraftingBlockEntity;
import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Uses AE2's exact CraftingBlockEntity class so its ordinary CPU scan indexes this unit. */
public final class StandalonePigmeeMentalmathUnitBlock extends CraftingUnitBlock implements PigmeeBlocks.TooltipBlock {
    public StandalonePigmeeMentalmathUnitBlock() {
        super(PigmeeBlocks.registeredProperties(BlockBehaviour.Properties.of()), new ICraftingUnitType() {
            @Override public long getStorageBytes() { return 256; }
            // AE2 supplies one base execution thread without coprocessors.
            @Override public int getAcceleratorThreads() { return 0; }
            @Override public Item getItemFromType() { return Ae2Blocks.PIGMEE_MENTALMATH_UNIT.asItem(); }
        });
        registerDefaultState(defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override public IOrientationStrategy getOrientationStrategy() { return OrientationStrategies.horizontalFacing(); }

    @SuppressWarnings("unchecked")
    public void initialize() {
        var type = (BlockEntityType<CraftingBlockEntity>) (BlockEntityType<?>) Ae2BlockEntities.PIGMEE_MENTALMATH_UNIT.get();
        setBlockEntity(CraftingBlockEntity.class, type, null, null);
        appeng.blockentity.AEBaseBlockEntity.registerBlockEntityItem(type, asItem());
    }

    @Override
    public void appendBlockTooltip(ItemStack stack, Item.TooltipContext context, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.pigmeecraft.pigmee_mentalmath_unit.1").withStyle(ChatFormatting.GRAY));
        tooltip.accept(Component.translatable("tooltip.pigmeecraft.pigmee_mentalmath_unit.2").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
