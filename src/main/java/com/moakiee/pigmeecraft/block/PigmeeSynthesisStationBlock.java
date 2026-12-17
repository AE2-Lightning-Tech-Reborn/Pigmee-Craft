package com.moakiee.pigmeecraft.block;

import appeng.block.AEBaseEntityBlock;
import appeng.menu.MenuOpener;
import appeng.menu.locator.MenuLocators;
import com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class PigmeeSynthesisStationBlock
        extends AEBaseEntityBlock<PigmeeSynthesisStationBlockEntity> {
    public PigmeeSynthesisStationBlock() {
        super(PigmeeBlocks.registeredProperties(metalProps(BlockBehaviour.Properties.of()).noOcclusion()));
    }

    @Override
    protected InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hitResult) {
        var blockEntity = getBlockEntity(level, pos);
        if (blockEntity == null) {
            return InteractionResult.PASS;
        }

        if (!level.isClientSide()) {
            MenuOpener.open(
                    PigmeeSynthesisStationMenu.TYPE,
                    player,
                    MenuLocators.forBlockEntity(blockEntity));
        }
        return InteractionResult.SUCCESS;
    }
}
