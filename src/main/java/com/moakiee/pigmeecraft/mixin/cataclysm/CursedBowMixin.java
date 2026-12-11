package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.entity.projectile.Phantom_Arrow_Entity;
import com.github.L_Ender.cataclysm.items.Cursed_bow;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Cursed_bow.class)
public abstract class CursedBowMixin {
    @Inject(method = "getPlayerLookTarget", at = @At("RETURN"), cancellable = true, remap = false)
    private void pigmeecraft$enhanceTargetLock(Level level, LivingEntity living, CallbackInfoReturnable<Entity> cir) {
        if (!CataclysmRuntime.wears(living, Variant.MALEDICTUS)) {
            return;
        }
        Entity enhanced = CataclysmRuntime.findCursedBowTarget(level, living, cir.getReturnValue());
        if (enhanced != cir.getReturnValue()) {
            cir.setReturnValue(enhanced);
        }
    }

    @WrapOperation(
            method = "shoot",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/server/level/ServerLevel;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean pigmeecraft$enableHomingForAllArrows(
            ServerLevel level,
            Entity entity,
            Operation<Boolean> original,
            ServerLevel shootLevel,
            LivingEntity shooter,
            InteractionHand hand,
            ItemStack weapon,
            List<ItemStack> projectileItems,
            float velocity,
            float inaccuracy,
            boolean isCrit,
            @Nullable Entity target) {
        if (entity instanceof AbstractArrow arrow && CataclysmRuntime.wears(shooter, Variant.MALEDICTUS)) {
            if (!(arrow instanceof Phantom_Arrow_Entity) || target == null) {
                Entity locked = CataclysmRuntime.findCursedBowTarget(level, shooter, target);
                CataclysmRuntime.markCursedHomingArrow(arrow, shooter, locked);
            }
        }
        return original.call(level, entity);
    }
}
