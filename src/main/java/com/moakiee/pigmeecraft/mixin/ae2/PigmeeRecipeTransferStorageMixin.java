package com.moakiee.pigmeecraft.mixin.ae2;

import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.KeyCounter;
import appeng.api.storage.StorageHelper;
import appeng.core.sync.packets.FillCraftingGridFromRecipePacket;
import appeng.helpers.IMenuCraftingPacket;
import appeng.items.storage.ViewCellItem;
import appeng.util.prioritylist.IPartitionList;
import com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;
import java.util.List;
import net.minecraft.core.NonNullList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = FillCraftingGridFromRecipePacket.class, remap = false)
public abstract class PigmeeRecipeTransferStorageMixin {
    @Shadow
    private NonNullList<Ingredient> getDesiredIngredients(Player player) {
        throw new AssertionError();
    }

    @Shadow
    private ItemStack takeIngredientFromPlayer(IMenuCraftingPacket menu, ServerPlayer player, Ingredient ingredient) {
        throw new AssertionError();
    }

    @Shadow
    private List<AEItemKey> findBestMatchingItemStack(Ingredient ingredient, IPartitionList filter, KeyCounter storage) {
        throw new AssertionError();
    }

    @Inject(method = "serverPacketData", at = @At("HEAD"), cancellable = true)
    private void pigmeecraft$fillStationGrid(ServerPlayer player, CallbackInfo callback) {
        if (!(player.containerMenu instanceof PigmeeSynthesisStationMenu menu)) {
            return;
        }
        callback.cancel();
        if (!menu.isValidMenu() || !menu.stillValid(player)
                || !(menu.getHost() instanceof PigmeeSynthesisStationBlockEntity host)) {
            return;
        }
        var matrix = menu.getCraftingMatrix();
        var storage = host.getInventory();
        var ingredients = getDesiredIngredients(player);
        var filter = ViewCellItem.createItemFilter(menu.getViewCells());
        var source = menu.getActionSource();
        for (int slot = 0; slot < matrix.size(); slot++) {
            var current = matrix.getStackInSlot(slot);
            var ingredient = ingredients.get(slot);
            if (!current.isEmpty() && ingredient.test(current)) {
                continue;
            }
            if (!current.isEmpty()) {
                current = current.copy();
                long inserted = StorageHelper.poweredInsert(host, storage, AEItemKey.of(current), current.getCount(), source);
                current.shrink((int) inserted);
                player.getInventory().add(current);
                matrix.setItemDirect(slot, current.isEmpty() ? ItemStack.EMPTY : current);
            }
            if (!current.isEmpty() || ingredient.isEmpty()) {
                continue;
            }
            for (var candidate : findBestMatchingItemStack(ingredient, filter, storage.getAvailableStacks())) {
                if (StorageHelper.poweredExtraction(host, storage, candidate, 1, source) == 1) {
                    current = candidate.toStack(1);
                    break;
                }
            }
            if (current.isEmpty()) {
                current = takeIngredientFromPlayer(menu, player, ingredient);
            }
            matrix.setItemDirect(slot, current);
        }
        menu.slotsChanged(matrix.toContainer());
    }
}
