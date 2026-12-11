package com.moakiee.pigmeecraft.mixin.workstation.client;

import com.mojang.blaze3d.vertex.VertexBuffer;
import java.util.Map;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(LevelRenderer.class)
public interface PigmeeLevelRendererAccess {
    @Accessor("starBuffer") VertexBuffer pigmeecraft$stars();
    @Accessor("skyBuffer") VertexBuffer pigmeecraft$sky();
    @Accessor("darkBuffer") VertexBuffer pigmeecraft$darkSky();
    @Accessor("playingJukeboxSongs") Map<BlockPos, SoundInstance> pigmeecraft$playingJukeboxSongs();
}
