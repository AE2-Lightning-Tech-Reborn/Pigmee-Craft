package com.moakiee.pigmeecraft.mixin.cataclysm.client;

import com.github.L_Ender.cataclysm.client.model.entity.Modern_Remnant_Model;
import com.github.L_Ender.lionfishapi.client.model.tools.AdvancedModelBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Modern_Remnant_Model.class)
public interface ModernRemnantModelAccessor {
    @Accessor(value = "helmet", remap = false)
    AdvancedModelBox pigmeecraft$helmet();
}
