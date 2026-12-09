package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

public final class AnvilPigmeeBlock extends FumoBlock {
    public static final BooleanProperty EMBER_MODE = BooleanProperty.create("ember_mode");
    private final Variant variant;

    AnvilPigmeeBlock(Variant variant) {
        super(Properties.of().sound(SoundType.WOOL).strength(0.5F).noOcclusion()
                .lightLevel(state -> state.getValue(EMBER_MODE) ? 5 : 0));
        this.variant = variant;
        registerDefaultState(defaultBlockState().setValue(EMBER_MODE, variant == Variant.EMBER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(EMBER_MODE);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return super.getStateForPlacement(context).setValue(EMBER_MODE, PigmeeStackData.ember(context.getItemInHand()));
    }

    public BlockState projectileState(ItemStack stack) {
        return defaultBlockState().setValue(EMBER_MODE, PigmeeStackData.ember(stack));
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean moved) {
        super.onPlace(state, level, pos, oldState, moved);
        if (!level.isClientSide() && variant != Variant.ROYAL) level.scheduleTick(pos, this, 20);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        AnvilPigmeeEffects.affectArea(level, pos, state.getValue(EMBER_MODE));
        level.scheduleTick(pos, this, 20);
    }
}
