package com.moakiee.pigmeecraft.client.ctm;

import java.util.ArrayList;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/** Six axial neighbours and twelve diagonals supply all six faces; no world data is cached. */
final class CtmNeighborhood {
    private static final Direction[] FACES = Direction.values();
    private static final int[][] CORNER_INDEX = new int[FACES.length][4];
    private static final BlockPos[] DIAGONALS;

    static {
        var offsets = new ArrayList<BlockPos>(12);
        for (Direction face : FACES) {
            for (var quadrant : CtmTileSelector.Quadrant.values()) {
                var offset = CtmFaceGeometry.cornerPos(BlockPos.ZERO, face, quadrant);
                if (!offsets.contains(offset)) offsets.add(offset);
                CORNER_INDEX[face.get3DDataValue()][quadrant.ordinal()] = offsets.indexOf(offset);
            }
        }
        DIAGONALS = offsets.toArray(BlockPos[]::new);
    }

    private CtmNeighborhood() {}

    static CtmConnectionState sample(ConnectionPredicate predicate, BlockAndTintGetter level,
            BlockPos pos, BlockState state) {
        boolean[] axial = new boolean[FACES.length];
        for (var face : FACES) axial[face.get3DDataValue()] = predicate.connects(level, pos, state, face);
        int diagonals = 0;
        for (int i = 0; i < DIAGONALS.length; i++) {
            if (predicate.connects(level, pos, state, pos.offset(DIAGONALS[i]))) diagonals |= 1 << i;
        }
        int[] edges = new int[FACES.length], corners = new int[FACES.length];
        for (var face : FACES) {
            int f = face.get3DDataValue();
            for (int i = 0; i < 4; i++) {
                if (axial[CtmFaceGeometry.neighborDir(face, i).get3DDataValue()]) edges[f] |= 1 << i;
                if ((diagonals & (1 << CORNER_INDEX[f][i])) != 0) corners[f] |= 1 << i;
            }
        }
        return new CtmConnectionState(axial, edges, corners);
    }
}
