package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.items.The_Incinerator;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(The_Incinerator.class)
public abstract class TheIncineratorMixin {
    @WrapOperation(
            method = "releaseUsing",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V"))
    private void pigmeecraft$reduceCooldown(
            ItemCooldowns cooldowns, Item item, int ticks, Operation<Void> original,
            ItemStack stack, Level level, LivingEntity living) {
        int adjusted = living instanceof Player player
                ? CataclysmRuntime.modifyIncineratorCooldown(player, ticks)
                : ticks;
        original.call(cooldowns, item, adjusted);
    }
}
