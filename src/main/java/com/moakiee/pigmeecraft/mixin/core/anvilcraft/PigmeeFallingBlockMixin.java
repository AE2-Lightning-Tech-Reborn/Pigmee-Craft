package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilCraftRuntime;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FallingBlockEntity.class)
abstract class PigmeeFallingBlockMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;move(Lnet/minecraft/world/entity/MoverType;Lnet/minecraft/world/phys/Vec3;)V"))
    private void pigmeecraft$hitEntity(FallingBlockEntity projectile, MoverType mover, Vec3 motion,
            Operation<Void> original) {
        AnvilCraftRuntime.checkProjectileHit(projectile, motion);
        original.call(projectile, mover, motion);
    }

    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity pigmeecraft$dropOriginalPigmee(FallingBlockEntity projectile, ItemLike item,
            Operation<ItemEntity> original) {
        ItemStack saved = PigmeeStackData.recoverProjectile(projectile);
        return saved.isEmpty() ? original.call(projectile, item) : projectile.spawnAtLocation(saved);
    }
}
