package com.moakiee.pigmeecraft.mixin.core.pigfriendship;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.registry.PigmeeEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(TemptGoal.class)
public abstract class PigFriendshipTemptGoalMixin {
    @Shadow @Final protected PathfinderMob mob;

    @ModifyReturnValue(method = "shouldFollow", at = @At("RETURN"))
    private boolean pigmeecraft$followPigFriend(boolean original, LivingEntity candidate) {
        return original || (this.mob instanceof Pig pig
                && candidate instanceof Player player
                && (player.hasEffect(PigmeeEffects.PIG_FRIENDSHIP.get())
                        || pig.isFood(player.getMainHandItem()) || pig.isFood(player.getOffhandItem())));
    }
}
