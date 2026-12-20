package com.moakiee.pigmeecraft.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.registry.PigmeeEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TemptGoal.class)
public abstract class PigFriendshipTemptGoalMixin {
    @Shadow @Final protected Mob mob;

    @ModifyReturnValue(method = "shouldFollow", at = @At("RETURN"))
    private boolean pigmeecraft$followPigFriend(boolean original, LivingEntity candidate) {
        return original || (this.mob.getType() == EntityTypes.PIG
                && candidate instanceof Player
                && candidate.hasEffect(PigmeeEffects.PIG_FRIENDSHIP));
    }
}
