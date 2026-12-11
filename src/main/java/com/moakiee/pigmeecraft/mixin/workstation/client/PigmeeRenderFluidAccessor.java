package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.moakiee.pigmeecraft.client.workstation.PigmeeRenderFluidAccess;
import it.unimi.dsi.fastutil.objects.Object2DoubleMap;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.fluids.FluidType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Entity.class)
public interface PigmeeRenderFluidAccessor extends PigmeeRenderFluidAccess {
    @Accessor(value = "forgeFluidTypeOnEyes", remap = false) void pigmeecraft$fluidOnEyes(FluidType type);
    @Accessor(value = "forgeFluidTypeHeight", remap = false) Object2DoubleMap<FluidType> pigmeecraft$fluidHeights();
}
