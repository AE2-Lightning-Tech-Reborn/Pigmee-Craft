package com.moakiee.pigmeecraft.mixin.cataclysm.client;

import com.github.L_Ender.cataclysm.client.model.entity.The_Baby_Leviathan_Model;
import com.github.L_Ender.lionfishapi.client.model.tools.AdvancedModelBox;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(The_Baby_Leviathan_Model.class)
public interface BabyLeviathanModelAccessor {
    @Accessor(value = "skul", remap = false)
    AdvancedModelBox pigmeecraft$skul();
}
