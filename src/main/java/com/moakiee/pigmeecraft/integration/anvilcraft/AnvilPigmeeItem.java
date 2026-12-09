package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import com.moakiee.pigmeecraft.item.FumoBlockItem;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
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
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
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
                player.displayClientMessage(message, true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
        }
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return USE_DURATION;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return variant == Variant.TRANSCENDENT ? UseAnim.BOW : UseAnim.TOOT_HORN;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int remaining) {
        int elapsed = USE_DURATION - remaining;
        if (elapsed >= 5 && elapsed % 4 == 1 && level instanceof ServerLevel server && PigmeeStackData.ember(stack)) {
            AnvilPigmeeEffects.breatheFire(server, user);
        }
    }

    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int remaining) {
        if (variant == Variant.TRANSCENDENT && USE_DURATION - remaining >= THROW_CHARGE
                && level instanceof ServerLevel server && user instanceof Player player && AnvilPigmees.loaded()) {
            AnvilCraftRuntime.throwPigmee(server, player, stack);
        }
    }

    @Override
    public int getEnchantmentValue() {
        return variant == Variant.FROST || variant == Variant.TRANSCENDENT ? 1 : super.getEnchantmentValue();
    }

    @Override
    public boolean isEnchantable(ItemStack stack) {
        return getEnchantmentValue() > 0 && !stack.isEnchanted();
    }

    @Override
    public boolean canApplyAtEnchantingTable(ItemStack stack, Enchantment enchantment) {
        return getEnchantmentValue() > 0 || super.canApplyAtEnchantingTable(stack, enchantment);
    }

    @Override
    public void appendHoverText(ItemStack stack, Level context, List<Component> lines, TooltipFlag flag) {
        super.appendHoverText(stack, context, lines, flag);
        if (variant == Variant.TRANSCENDENT) {
            lines.add(PigmeeStackData.modeName(stack).withStyle(ChatFormatting.AQUA));
            lines.add(Component.translatable("tooltip.pigmeecraft.transcendent_pigmee_fumo.smithing",
                    PigmeeStackData.consumptionPercent(stack)).withStyle(ChatFormatting.GRAY));
            ItemStack template = PigmeeStackData.template(stack);
            if (!template.isEmpty()) {
                lines.add(Component.translatable("message.pigmeecraft.pigmee_template", template.getHoverName())
                        .withStyle(ChatFormatting.GRAY));
            }
        }
    }
}
