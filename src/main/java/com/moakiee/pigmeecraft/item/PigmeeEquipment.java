package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

import java.util.function.Predicate;

@net.neoforged.fml.common.EventBusSubscriber(modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID)
public final class PigmeeEquipment {
    public static boolean matchesRainbowName(Component name) {
        return name != null && "jeb_".equals(name.getString());
    }

    public static boolean isPigmee(ItemStack stack) {
        return stack.is(PigmeeFumos.PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get())
                || (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() && stack.is(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get()));
    }

    public static boolean isWearingPigmee(Player player) {
        return isWearing(player, PigmeeEquipment::isPigmee);
    }

    public static boolean isWearingFlyingPigmee(Player player) {
        return isWearing(player, stack -> stack.is(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get()));
    }

    private static boolean isWearing(Player player, Predicate<ItemStack> predicate) {
        return predicate.test(player.getItemBySlot(EquipmentSlot.HEAD))
                || (ModList.get().isLoaded("curios") && CuriosBridge.isWearing(player, predicate));
    }

    private static final class CuriosBridge {
        private static boolean isWearing(Player player, Predicate<ItemStack> predicate) {
            return top.theillusivec4.curios.api.CuriosApi.getCuriosInventory(player)
                    .flatMap(inventory -> inventory.getStacksHandler("head"))
                    .map(
                            handler -> {
                                var stacks = handler.getStacks();
                                for (int slot = 0; slot < stacks.getSlots(); slot++) {
                                    if (predicate.test(stacks.getStackInSlot(slot))) {
                                        return true;
                                    }
                                }
                                return false;
                            })
                    .orElse(false);
        }
    }

    @net.neoforged.bus.api.SubscribeEvent
    public static void onTooltip(
            net.neoforged.neoforge.event.entity.player.ItemTooltipEvent event) {
        if (isPigmee(event.getItemStack())) {
            event.getToolTip()
                    .add(
                            Component.translatable("tooltip.pigmeecraft.pigmee_lightning_sense")
                                    .withStyle(ChatFormatting.AQUA));
        }
    }
}
