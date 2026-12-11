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
    public record VisibleItem(String slot, ItemStack stack) {}
    public static java.util.List<VisibleItem> visibleItems(Player player) {
        var result = new java.util.ArrayList<VisibleItem>();
        CuriosApi.getCuriosInventory(player).ifPresent(inventory -> inventory.getCurios().forEach((name, handler) -> {
            var stacks = handler.getStacks(); var cosmetics = handler.getCosmeticStacks(); var renders = handler.getRenders(); var active = handler.getActiveStates();
            for (int slot = 0; slot < stacks.getSlots() && result.size() < 16; slot++) {
                if (slot >= renders.size() || !renders.get(slot) || slot >= active.size() || !active.get(slot)) continue;
                var cosmetic = slot < cosmetics.getSlots() ? cosmetics.getStackInSlot(slot) : ItemStack.EMPTY;
                var item = cosmetic.isEmpty() ? stacks.getStackInSlot(slot) : cosmetic;
                if (!item.isEmpty()) result.add(new VisibleItem(name, item.copy()));
            }
        }));
        return java.util.List.copyOf(result);
    }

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
