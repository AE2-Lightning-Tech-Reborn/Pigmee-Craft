package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.items.The_Incinerator;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemCooldowns;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(The_Incinerator.class)
public abstract class TheIncineratorMixin {
    @Redirect(
            method = "releaseUsing",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/item/ItemCooldowns;addCooldown(Lnet/minecraft/world/item/Item;I)V"))
    private void pigmeecraft$reduceCooldown(
            ItemCooldowns cooldowns, Item item, int ticks, ItemStack stack, Level level, LivingEntity living, int timeLeft) {
        int adjusted = living instanceof Player player
                ? CataclysmRuntime.modifyIncineratorCooldown(player, ticks)
                : ticks;
        cooldowns.addCooldown(item, adjusted);
    }
}
