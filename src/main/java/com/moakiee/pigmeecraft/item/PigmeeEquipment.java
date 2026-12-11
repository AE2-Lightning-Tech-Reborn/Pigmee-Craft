package com.moakiee.pigmeecraft.item;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmeeItem;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.util.function.Predicate;

public final class PigmeeEquipment {
    public static boolean matchesRainbowName(Component name) {
        return name != null && "jeb_".equals(name.getString());
    }

    public static boolean isPigmee(ItemStack stack) {
        return stack.getItem() instanceof AnvilPigmeeItem
                || stack.getItem() instanceof com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmeeItem
                || stack.is(PigmeeFumos.PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.HAKIMI_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get())
                || stack.is(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get());
    }

    public static boolean isWearingPigmee(Player player) {
        return isWearing(player, PigmeeEquipment::isPigmee);
    }

    public static boolean isWearingFlyingPigmee(Player player) {
        return isWearing(player, stack -> stack.is(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get()));
    }

    private static boolean isWearing(Player player, Predicate<ItemStack> predicate) {
        return predicate.test(player.getItemBySlot(EquipmentSlot.HEAD))
                || (ModList.get().isLoaded("curios") && com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration.isWearing(player, predicate));
    }

}
