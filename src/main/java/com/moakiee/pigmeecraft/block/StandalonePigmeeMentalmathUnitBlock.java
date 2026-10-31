package com.moakiee.pigmeecraft.block;

import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import appeng.api.orientation.IOrientationStrategy;
import appeng.api.orientation.OrientationStrategies;
import appeng.block.crafting.CraftingUnitBlock;
import appeng.block.crafting.ICraftingUnitType;
import appeng.blockentity.crafting.CraftingBlockEntity;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Uses AE2's exact CraftingBlockEntity class so its ordinary CPU scan indexes this unit. */
public final class StandalonePigmeeMentalmathUnitBlock extends CraftingUnitBlock {
    public StandalonePigmeeMentalmathUnitBlock() {
        super(new ICraftingUnitType() {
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
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_mentalmath_unit.1").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.pigmeecraft.pigmee_mentalmath_unit.standalone").withStyle(ChatFormatting.LIGHT_PURPLE));
    }
}
