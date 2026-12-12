package com.moakiee.pigmeecraft.integration.cataclysm;

import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;

public final class CataclysmPigmeeBlock extends FumoBlock {
    private final Variant variant;

    CataclysmPigmeeBlock(Variant variant) {
        super();
        this.variant = variant;
    }

    public Variant variant() {
        return variant;
    }

    public boolean hasMovingParts() {
        return variant == Variant.SCYLLA || variant == Variant.MALEDICTUS || variant == Variant.LEVIATHAN;
    }
}
