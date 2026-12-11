package com.moakiee.pigmeecraft.mixin.workstation;

import net.minecraft.world.item.CreativeModeTab;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(CreativeModeTab.class)
public interface PigmeeCreativeTabAccessor {
    @Accessor("displayItemsGenerator")
    CreativeModeTab.DisplayItemsGenerator pigmeecraft$displayGenerator();
}
