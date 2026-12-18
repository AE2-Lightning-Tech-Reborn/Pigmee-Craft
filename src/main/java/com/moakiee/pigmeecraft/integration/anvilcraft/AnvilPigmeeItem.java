package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.item.FumoBlockItem;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.level.Level;

public final class AnvilPigmeeItem extends FumoBlockItem {
    private static final int USE_DURATION = 72_000;
    private static final int THROW_CHARGE = 20;
    private final Variant variant;

    AnvilPigmeeItem(AnvilPigmeeBlock block, Properties properties, Variant variant) {
        super(block, properties, "tooltip.pigmeecraft." + variant.id);
        this.variant = variant;
    }

    Variant variant() {
        return variant;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (startsUsing() && context.getPlayer() != null && !context.getPlayer().isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        return super.useOn(context);
    }

    private boolean startsUsing() {
        return variant == Variant.EMBER || variant == Variant.TRANSCENDENT;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!startsUsing()) return super.use(level, player, hand);
        if (player.isShiftKeyDown() && variant == Variant.TRANSCENDENT) {
            if (!level.isClientSide()) {
                ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND
                        ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                Component message;
                if (PigmeeSmithing.bindTemplate(stack, other, level)) {
                    message = Component.translatable("message.pigmeecraft.pigmee_template", other.getHoverName());
                } else {
                    PigmeeStackData.toggleMode(stack);
                    message = PigmeeStackData.modeName(stack);
                }
                player.sendOverlayMessage(message);
            }
            return InteractionResult.SUCCESS;
        }
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return USE_DURATION;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return variant == Variant.TRANSCENDENT ? ItemUseAnimation.BOW : ItemUseAnimation.TOOT_HORN;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        int elapsed = USE_DURATION - remaining;
        if (elapsed >= 5 && elapsed % 4 == 1 && level instanceof ServerLevel server && PigmeeStackData.ember(stack)) {
            AnvilPigmeeEffects.breatheFire(server, user);
        }
    }

    @Override
    public boolean releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (variant == Variant.TRANSCENDENT && USE_DURATION - remaining >= THROW_CHARGE
                && level instanceof ServerLevel server && user instanceof Player player && AnvilPigmees.loaded()) {
            AnvilCraftRuntime.throwPigmee(server, player, stack);
            return true;
        }
        return false;
    }

    @Override
    public boolean supportsEnchantment(ItemStack stack, Holder<Enchantment> enchantment) {
        return variant == Variant.FROST || variant == Variant.TRANSCENDENT
                || super.supportsEnchantment(stack, enchantment);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, net.minecraft.world.item.component.TooltipDisplay display, java.util.function.Consumer<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, display, lines, flag);
        if (variant == Variant.TRANSCENDENT) {
            lines.accept(PigmeeStackData.modeName(stack).withStyle(ChatFormatting.AQUA));
            lines.accept(Component.translatable("tooltip.pigmeecraft.transcendent_pigmee_fumo.smithing",
                    PigmeeStackData.consumptionPercent(stack)).withStyle(ChatFormatting.GRAY));
            ItemStack template = PigmeeStackData.template(stack);
            if (!template.isEmpty()) {
                lines.accept(Component.translatable("message.pigmeecraft.pigmee_template", template.getHoverName())
                        .withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
