package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.AnimationMonster.BossMonsters.LLibrary_Boss_Monster;
import com.github.L_Ender.cataclysm.entity.AnimationMonster.LLibrary_Monster;
import com.github.L_Ender.cataclysm.init.ModTag;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LLibrary_Boss_Monster.class)
public abstract class LLibraryBossMonsterMixin extends LLibrary_Monster {
    @Shadow(remap = false)
    private int self_regen;

    @Shadow(remap = false)
    public abstract int HealCooldown();

    protected LLibraryBossMonsterMixin(EntityType entity, Level world) {
        super(entity, world);
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$bypassBossLimits(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!CataclysmRuntime.bypassesBossLimits(this, source)) {
            return;
        }
        if (this.isInvulnerableTo(source)) {
            cir.setReturnValue(false);
            return;
        }
        boolean flag = super.hurt(source, amount);
        if (flag && source.is(ModTag.BLOCK_SELF_REGEN)) {
            this.self_regen = this.HealCooldown();
        }
        cir.setReturnValue(flag);
    }
}
