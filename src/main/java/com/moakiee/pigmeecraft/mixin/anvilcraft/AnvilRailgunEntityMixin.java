package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeBlock;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import dev.dubhe.anvilcraft.entity.RailgunAnvilEntity;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = RailgunAnvilEntity.class, remap = false)
abstract class AnvilRailgunEntityMixin {
    @WrapOperation(method = "getAmmoDamageMultiplier", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;is(Ljava/lang/Object;)Z", ordinal = 0))
    private boolean pigmeecraft$transcendenceDamage(BlockState state, Object anvil, Operation<Boolean> original) {
        return state.getBlock() instanceof AnvilPigmeeBlock || original.call(state, anvil);
    }

    @WrapOperation(method = "hit", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurtServer(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)Z"))
    private boolean pigmeecraft$elementalImpact(Entity target, net.minecraft.server.level.ServerLevel level, DamageSource source, float amount, Operation<Boolean> original) {
        boolean hit = original.call(target, level, source, amount);
        var shot = (RailgunAnvilEntity) (Object) this;
        BlockState state = shot.getBlockState();
        if (hit && target instanceof LivingEntity living && state.getBlock() instanceof AnvilPigmeeBlock) {
            AnvilPigmeeEffects.projectileHit(living, state.getValue(AnvilPigmeeBlock.EMBER_MODE));
        }
        return hit;
    }

    @WrapOperation(method = "convertToFallingBlock", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/Level;addFreshEntity(Lnet/minecraft/world/entity/Entity;)Z"))
    private boolean pigmeecraft$carryAmmoIntoAccelerator(Level level, Entity entity, Operation<Boolean> original) {
        var shot = (RailgunAnvilEntity) (Object) this;
        if (entity instanceof FallingBlockEntity falling && shot.getBlockState().getBlock() instanceof AnvilPigmeeBlock) {
            falling.blockData = shot.blockData;
            PigmeeStackData.copyProjectile(shot, falling);
        }
        return original.call(level, entity);
    }

    @ModifyReturnValue(method = "getReturnedItem", at = @At("RETURN"))
    private ItemStack pigmeecraft$returnOriginalAmmo(ItemStack original) {
        return PigmeeStackData.recoverProjectile((RailgunAnvilEntity) (Object) this, original);
    }
}
