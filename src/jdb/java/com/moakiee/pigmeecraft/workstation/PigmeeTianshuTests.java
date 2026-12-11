package com.moakiee.pigmeecraft.workstation;

import appeng.api.util.AEColor;
import appeng.blockentity.networking.CableBusBlockEntity;
import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEParts;
import com.moakiee.ae2lt.block.TianshuSupercomputerControllerBlock;
import com.moakiee.ae2lt.blockentity.TianshuSupercomputerControllerBlockEntity;
import com.moakiee.ae2lt.logic.tianshu.TianshuMultiblockScanner;
import com.moakiee.ae2lt.logic.tianshu.TianshuMultiblockTemplate;
import com.moakiee.ae2lt.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft_pigmee_tianshu")
@PrefixGameTestTemplate(false)
public final class PigmeeTianshuTests {
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void formedTianshuReturnsTheWorkstationOrderToMe(GameTestHelper helper) {
        PigmeeAe2CommandTests.runAutomaticCrafting(helper, (actor, terminal) -> {
            var level = helper.getLevel();
            var controllerPos = terminal.above(3).east(3);
            var facing = Direction.WEST;
            int last = TianshuMultiblockTemplate.SIZE - 1;
            for (var local : BlockPos.betweenClosed(BlockPos.ZERO, new BlockPos(last, last, last))) {
                var state = structureBlock(local, facing);
                if (state != null) {
                    var target = TianshuMultiblockScanner.worldPos(controllerPos, local, facing);
                    level.setBlockAndUpdate(target, state);
                }
            }
            for (int height = 1; height <= 2; height++) {
                var cablePos = terminal.above(height);
                level.setBlockAndUpdate(cablePos, AEBlocks.CABLE_BUS.block().defaultBlockState());
                var bus = (CableBusBlockEntity) level.getBlockEntity(cablePos);
                bus.addPart(AEParts.GLASS_CABLE.item(AEColor.TRANSPARENT), null, actor);
            }
            helper.runAfterDelay(10, () -> {
                var controller = (TianshuSupercomputerControllerBlockEntity) level.getBlockEntity(controllerPos);
                controller.scanNow();
                helper.assertTrue(controller.isFormed(), "native Tianshu multiblock forms around its lower ME port");
            });
        });
    }

    private static BlockState structureBlock(BlockPos local, Direction facing) {
        return switch (TianshuMultiblockTemplate.roleAt(local)) {
            case CONTROLLER -> ModBlocks.TIANSHU_SUPERCOMPUTER_CONTROLLER.get().defaultBlockState()
                    .setValue(TianshuSupercomputerControllerBlock.FACING, facing);
            case CASING -> ModBlocks.TIANSHU_SUPERCOMPUTER_CASING.get().defaultBlockState();
            case COOLING -> ModBlocks.PHASE_CHANGE_COOLING_UNIT.get().defaultBlockState();
            case GLASS -> ModBlocks.TIANSHU_SUPERCOMPUTER_GLASS.get().defaultBlockState();
            case PORT_CANDIDATE -> local.equals(TianshuMultiblockTemplate.LOWER_PORT)
                    ? ModBlocks.TIANSHU_SUPERCOMPUTER_PORT.get().defaultBlockState()
                    : ModBlocks.PHASE_CHANGE_COOLING_UNIT.get().defaultBlockState();
            case CORE_RESERVED -> {
                if (local.equals(new BlockPos(3, 3, 3))) yield ModBlocks.BASELINE_SUPERCOMPUTING_UNIT.get().defaultBlockState();
                if (local.equals(new BlockPos(3, 3, 2))) yield ModBlocks.PARALLEL_SUPERCOMPUTING_UNIT.get().defaultBlockState();
                if (local.equals(new BlockPos(3, 3, 4))) yield ModBlocks.STORAGE_SUPERCOMPUTING_UNIT.get().defaultBlockState();
                yield ModBlocks.TIANSHU_BLANK_UNIT.get().defaultBlockState();
            }
            case IGNORED -> null;
        };
    }
}
