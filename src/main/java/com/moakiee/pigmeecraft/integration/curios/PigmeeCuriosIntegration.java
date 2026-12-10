package com.moakiee.pigmeecraft.integration.curios;

import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.common.inventory.container.CuriosContainer;
import top.theillusivec4.curios.common.inventory.container.CuriosContainerProvider;

/** Loaded only when Curios is present; cosmetic slots do not grant equipment abilities. */
public final class PigmeeCuriosIntegration {
    private PigmeeCuriosIntegration() {}

    public static boolean isWearing(Player player, Predicate<ItemStack> predicate) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inventory -> inventory.getStacksHandler("head"))
                .map(handler -> {
                    var stacks = handler.getStacks();
                    var active = handler.getActiveStates();
                    for (int slot = 0; slot < stacks.getSlots(); slot++) {
                        if (slot < active.size() && active.get(slot) && predicate.test(stacks.getStackInSlot(slot))) return true;
                    }
                    return false;
                })
                .orElse(false);
    }

    public static int sumHeadItems(Player player, ToIntFunction<ItemStack> value) {
        return CuriosApi.getCuriosInventory(player)
                .flatMap(inventory -> inventory.getStacksHandler("head"))
                .map(handler -> {
                    var stacks = handler.getStacks();
                    var active = handler.getActiveStates();
                    int total = 0;
                    for (int slot = 0; slot < stacks.getSlots(); slot++) {
                        if (slot < active.size() && active.get(slot)) total += value.applyAsInt(stacks.getStackInSlot(slot));
                    }
                    return total;
                })
                .orElse(0);
    }

    public static boolean openMenu(ServerPlayer player) {
        return CuriosApi.getCuriosInventory(player).filter(handler -> handler.getVisibleSlots() > 0).isPresent()
                && player.openMenu(new CuriosContainerProvider()).isPresent();
    }

    public static boolean isMenu(AbstractContainerMenu menu) {
        return menu instanceof CuriosContainer;
    }

    public static boolean toggleCosmetics(AbstractContainerMenu menu) {
        var curios = (CuriosContainer) menu;
        if (!curios.hasCosmetics) return false;
        curios.toggleCosmetics();
        return true;
    }

    public static void page(AbstractContainerMenu menu, int delta) {
        var curios = (CuriosContainer) menu;
        if (delta > 0 && curios.currentPage + 1 < curios.totalPages) curios.nextPage();
        if (delta < 0 && curios.currentPage > 0) curios.prevPage();
    }

    public static Component title(AbstractContainerMenu menu) {
        var curios = (CuriosContainer) menu;
        return Component.translatable(curios.isViewingCosmetics
                ? "screen.pigmeecraft.pigmee_curios_cosmetic_title" : "screen.pigmeecraft.pigmee_curios_title",
                curios.currentPage + 1, Math.max(1, curios.totalPages));
    }
}
