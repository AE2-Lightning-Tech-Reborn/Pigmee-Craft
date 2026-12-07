package com.moakiee.pigmeecraft.client.render;

import net.minecraft.client.resources.model.BakedModel;

/** Marks Flying Pigmee item for custom animated wing rendering while preserving all item/head display transforms. */
final class FlyingPigmeeBakedModel extends SpinningFumoBakedModel {
    FlyingPigmeeBakedModel(BakedModel originalModel) {
        super(originalModel);
    }

    @Override
    public boolean isCustomRenderer() {
        return true;
    }
}
