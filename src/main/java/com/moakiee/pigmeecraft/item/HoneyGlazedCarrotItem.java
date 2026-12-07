package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.registry.PigmeeEffects;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

public final class HoneyGlazedCarrotItem extends Item {
    public static final int PIG_FRIENDSHIP_DURATION_TICKS = 180 * 20;

    public static final FoodProperties FOOD = new FoodProperties.Builder()
            .nutrition(6)
            .saturationModifier(0.6F)
            .alwaysEdible()
            .effect(() -> new MobEffectInstance(PigmeeEffects.PIG_FRIENDSHIP, PIG_FRIENDSHIP_DURATION_TICKS, 0), 1.0F)
            .build();

    public HoneyGlazedCarrotItem(Properties properties) {
        super(properties.food(FOOD));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide) {
            entity.removeEffect(MobEffects.POISON);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.pigmeecraft.honey_glazed_carrot.1")
                .withStyle(ChatFormatting.GOLD));
        tooltip.add(Component.translatable("tooltip.pigmeecraft.honey_glazed_carrot.2")
                .withStyle(ChatFormatting.GRAY));
    }
}
