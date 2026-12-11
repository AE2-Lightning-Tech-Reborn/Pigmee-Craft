package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.items.Gauntlet_of_Guard;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gauntlet_of_Guard.class)
public abstract class GauntletOfGuardMixin {
    @Shadow
    public abstract int getUseDuration(ItemStack stack, LivingEntity entity);

    @Inject(method = "onUseTick", at = @At("TAIL"))
    private void pigmeecraft$dealChannelingDamage(Level level, LivingEntity user, ItemStack stack, int count, CallbackInfo ci) {
        int elapsed = this.getUseDuration(stack, user) - count;
        CataclysmRuntime.tickGauntletBonusDamage(level, user, elapsed);
    }
}
