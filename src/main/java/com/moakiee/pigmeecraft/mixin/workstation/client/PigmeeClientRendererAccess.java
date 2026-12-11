package com.moakiee.pigmeecraft.mixin.workstation.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(Minecraft.class)
public interface PigmeeClientRendererAccess {
    @Mutable
    @Accessor("levelRenderer")
    void pigmeecraft$setLevelRenderer(LevelRenderer renderer);
}
