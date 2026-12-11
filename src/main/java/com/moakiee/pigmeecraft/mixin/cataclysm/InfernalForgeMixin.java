package com.moakiee.pigmeecraft.mixin.cataclysm;

import com.github.L_Ender.cataclysm.items.Infernal_forge;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmRuntime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.UseOnContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Infernal_forge.class)
public abstract class InfernalForgeMixin {
    @ModifyVariable(method = "EarthQuake", at = @At("STORE"), ordinal = 0, remap = false)
    private boolean pigmeecraft$alwaysIgniteWithMonstrosityPigmee(boolean berserk, UseOnContext context, Player player) {
        return berserk || CataclysmRuntime.wears(player, Variant.MONSTROSITY);
    }
}
