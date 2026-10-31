package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Registered only by the Lightning Tech integration. */
public final class LightningTechPigmeeFeatures {
    private LightningTechPigmeeFeatures() {}

    public static boolean shouldTintLightning(Player player, LightningBolt bolt) {
        return PigmeeEquipment.isWearingPigmee(player) && LightningTechIntegration.isNaturalLightning(bolt);
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        var stack = event.getItemStack();
        if (!PigmeeEquipment.isPigmee(stack)) return;
        event.getToolTip().add(Component.translatable("tooltip.pigmeecraft.lt.lightning_sense")
                .withStyle(ChatFormatting.AQUA));
        if (stack.is(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.pigmeecraft.lt.creative_conversion")
                    .withStyle(ChatFormatting.AQUA));
        }
        if (stack.is(PigmeeFumos.PIGMEE_FUMO_ITEM.get()) || stack.is(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get())) {
            event.getToolTip().add(Component.translatable("tooltip.pigmeecraft.lt.rainbow_acquisition")
                    .withStyle(ChatFormatting.AQUA));
        }
    }
}
