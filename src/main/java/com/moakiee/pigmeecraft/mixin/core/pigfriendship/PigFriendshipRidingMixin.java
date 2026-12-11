package com.moakiee.pigmeecraft.mixin.core.pigfriendship;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.moakiee.pigmeecraft.client.PigFriendshipClientInput;
import com.moakiee.pigmeecraft.registry.PigmeeEffects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ItemBasedSteering;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Pig.class)
public abstract class PigFriendshipRidingMixin extends Animal {
    @Unique private static final TagKey<Item> PIGMEE_PIG_FOOD = ItemTags.create(new ResourceLocation("pig_food"));
    private static final double HORSE_LIKE_SPEED_FACTOR = 0.65D;

    @Shadow
    @Final
    private ItemBasedSteering steering;

    @Shadow
    public abstract boolean isSaddled();

    protected PigFriendshipRidingMixin(EntityType<? extends Animal> type, Level level) {
        super(type, level);
    }

    @Override
    public float maxUpStep() {
        float step = super.maxUpStep();
        return getControllingPassenger() instanceof Player player && player.hasEffect(PigmeeEffects.PIG_FRIENDSHIP.get())
                ? Math.max(step, 1.0F) : step;
    }

    @ModifyReturnValue(method = "isFood", at = @At("RETURN"))
    private boolean pigmeecraft$acceptTaggedPigFood(boolean original, ItemStack stack) {
        return original || stack.is(PIGMEE_PIG_FOOD);
    }

    @ModifyReturnValue(method = "getControllingPassenger", at = @At("RETURN"))
    private LivingEntity pigmeecraft$controlSaddledPigWithoutStick(LivingEntity original) {
        if (original != null) {
            return original;
        }
        if (this.isSaddled()
                && getFirstPassenger() instanceof Player player
                && player.hasEffect(PigmeeEffects.PIG_FRIENDSHIP.get())) {
            return player;
        }
        return null;
    }

    @ModifyReturnValue(method = "getRiddenInput", at = @At("RETURN"))
    private Vec3 pigmeecraft$horseLikeRiddenInput(Vec3 original, Player player, Vec3 travelVector) {
        if (!player.hasEffect(PigmeeEffects.PIG_FRIENDSHIP.get())) {
            return original;
        }
        float strafe = player.xxa * 0.5F;
        float forward = player.zza;
        if (forward <= 0.0F) {
            forward *= 0.25F;
        }
        return new Vec3(strafe, 0.0D, forward);
    }

    @ModifyReturnValue(method = "getRiddenSpeed", at = @At("RETURN"))
    private float pigmeecraft$horseLikeRiddenSpeed(float original, Player player) {
        if (!player.hasEffect(PigmeeEffects.PIG_FRIENDSHIP.get())) {
            return original;
        }
        return (float) (getAttributeValue(Attributes.MOVEMENT_SPEED)
                * HORSE_LIKE_SPEED_FACTOR
                * this.steering.boostFactor());
    }

    @Inject(method = "tickRidden", at = @At("TAIL"))
    private void pigmeecraft$forwardRiderJump(Player player, Vec3 travelVector, CallbackInfo ci) {
        if (!player.hasEffect(PigmeeEffects.PIG_FRIENDSHIP.get())) {
            return;
        }
        boolean riderJumping = player.level().isClientSide
                ? PigFriendshipClientInput.isLocalRiderJumping(player)
                : ((LivingEntityJumpingAccessor) player).pigmeecraft$isJumping();
        if (!riderJumping) {
            setJumping(false);
            return;
        }
        if (isInWater() || isInLava()) {
            setJumping(true);
            return;
        }
        setJumping(false);
        if (onGround()) {
            jumpFromGround();
        }
    }
}
