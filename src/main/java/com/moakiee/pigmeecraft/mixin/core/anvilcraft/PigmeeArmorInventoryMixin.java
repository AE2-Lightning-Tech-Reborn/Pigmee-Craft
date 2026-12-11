package com.moakiee.pigmeecraft.mixin.core.anvilcraft;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import java.util.function.Consumer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Inventory.class)
abstract class PigmeeArmorInventoryMixin {
    @WrapOperation(method = "hurtArmor", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;hurtAndBreak(ILnet/minecraft/world/entity/LivingEntity;Ljava/util/function/Consumer;)V"))
    private <T extends LivingEntity> void pigmeecraft$protectArmor(ItemStack stack, int damage, T owner,
            Consumer<T> onBreak, Operation<Void> original, DamageSource source) {
        boolean helmet = stack == owner.getItemBySlot(EquipmentSlot.HEAD);
        if (!AnvilPigmeeEffects.protectsArmor(owner, helmet, source)) {
            original.call(stack, damage, owner, onBreak);
        }
    }
}
