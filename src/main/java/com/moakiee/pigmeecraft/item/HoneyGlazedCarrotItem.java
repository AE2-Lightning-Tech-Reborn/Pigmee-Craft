package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.registry.PigmeeEffects;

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
            .build();

    public HoneyGlazedCarrotItem(Properties properties) {
        super(properties.food(FOOD));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
        ItemStack result = super.finishUsingItem(stack, level, entity);
        if (!level.isClientSide()) {
            entity.addEffect(new MobEffectInstance(PigmeeEffects.PIG_FRIENDSHIP, PIG_FRIENDSHIP_DURATION_TICKS, 0));
            entity.removeEffect(MobEffects.POISON);
        }
        return result;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.pigmeecraft.honey_glazed_carrot")
                .withStyle(ChatFormatting.GRAY));
    }
}
