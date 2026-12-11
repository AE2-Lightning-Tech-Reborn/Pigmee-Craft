package com.moakiee.pigmeecraft.client.workstation;

import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import net.neoforged.neoforge.fluids.FluidType;

public interface PigmeeRenderFluidAccess {
    void pigmeecraft$fluidOnEyes(FluidType type);
    Object2DoubleMap<FluidType> pigmeecraft$fluidHeights();
}
