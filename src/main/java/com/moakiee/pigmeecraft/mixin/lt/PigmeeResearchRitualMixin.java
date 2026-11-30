package com.moakiee.pigmeecraft.mixin.lt;

import com.moakiee.pigmeecraft.logic.research.ResearchRitualService;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LightningBolt;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.moakiee.ae2lt.logic.research.ResearchRitualService", remap = false)
public abstract class PigmeeResearchRitualMixin {
    @Inject(method = "markRitualLightning", at = @At("TAIL"), remap = false)
    private static void pigmeecraft$markLightning(LightningBolt lightningBolt, BlockPos ionizerPos,
            CallbackInfo callbackInfo) {
        ResearchRitualService.markRitualLightning(lightningBolt, ionizerPos);
    }
}
