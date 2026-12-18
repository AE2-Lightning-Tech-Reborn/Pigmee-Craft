package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.PigmeeStackData;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FallingBlockEntity.class)
abstract class PigmeeFallingBlockMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/item/FallingBlockEntity;spawnAtLocation(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/level/ItemLike;)Lnet/minecraft/world/entity/item/ItemEntity;"))
    private ItemEntity pigmeecraft$dropOriginalAmmo(FallingBlockEntity falling, net.minecraft.server.level.ServerLevel level, ItemLike item, Operation<ItemEntity> original) {
        ItemStack saved = PigmeeStackData.recoverProjectile(falling, ItemStack.EMPTY);
        return saved.isEmpty() ? original.call(falling, level, item) : falling.spawnAtLocation(level, saved);
    }
}
