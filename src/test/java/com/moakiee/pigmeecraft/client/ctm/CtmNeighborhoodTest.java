package com.moakiee.pigmeecraft.client.ctm;

import static org.junit.jupiter.api.Assertions.*;
import java.util.HashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class CtmNeighborhoodTest {
    @Test void eachNeighbourIsReadOnceAndAffectsExactlyTheOriginalFaceBits() {
        var pos = new BlockPos(-16, 73, 31);
        for (int x = -1; x <= 1; x++) for (int y = -1; y <= 1; y++) for (int z = -1; z <= 1; z++) {
            var match = pos.offset(x, y, z);
            var queried = new HashSet<BlockPos>();
            var state = CtmNeighborhood.sample((world, self, block, neighbour) -> {
                assertTrue(queried.add(neighbour), "repeated query: " + neighbour);
                return match.equals(neighbour);
            }, null, pos, null);
            assertEquals(18, queried.size());
            for (var face : Direction.values()) {
                assertEquals(match.equals(pos.relative(face)), state.culled(face));
                for (int i = 0; i < 4; i++) {
                    assertEquals(match.equals(pos.relative(CtmFaceGeometry.neighborDir(face, i))),
                            (state.edges(face) & (1 << i)) != 0);
                    assertEquals(match.equals(CtmFaceGeometry.cornerPos(pos, face, CtmTileSelector.Quadrant.values()[i])),
                            (state.corners(face) & (1 << i)) != 0);
                }
            }
        }
    }
}
