package com.moakiee.pigmeecraft.integration.curios;

import java.util.function.Predicate;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;

/** Loaded only when Curios is present; cosmetic slots do not grant equipment abilities. */
public final class PigmeeCuriosIntegration {
    private PigmeeCuriosIntegration() {}

    public static boolean isWearing(Player player, Predicate<ItemStack> predicate) {
        return CuriosApi.getCuriosInventory(player).resolve()
                .flatMap(inventory -> inventory.getStacksHandler("head"))
                .map(handler -> {
                    var stacks = handler.getStacks();
                    for (int slot = 0; slot < stacks.getSlots(); slot++) {
                        if (predicate.test(stacks.getStackInSlot(slot))) return true;
                    }
                    return false;
                })
                .orElse(false);
    }
}
