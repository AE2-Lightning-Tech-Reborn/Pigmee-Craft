package com.moakiee.pigmeecraft.mixin.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeEffects;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Villager.class)
abstract class PigmeeVillagerMixin {
    @Inject(method = "updateSpecialPrices", at = @At("TAIL"))
    private void pigmeecraft$royalDiscount(Player player, CallbackInfo ci) {
        if (!AnvilPigmeeEffects.wearsRoyal(player)) return;
        ((Villager) (Object) this).getOffers().forEach(offer ->
                offer.addToSpecialPriceDiff(-Math.max(1, offer.getBaseCostA().getCount() / 5)));
    }
}
