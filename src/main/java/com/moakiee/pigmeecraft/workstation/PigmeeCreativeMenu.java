package com.moakiee.pigmeecraft.workstation;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Virtual catalog sources and the proxy's real inventory have distinct click rules. */
final class PigmeeCreativeMenu extends AbstractContainerMenu {
    static final int PAGE_SIZE = 54;
    private final PigmeeServerPlayer actor;
    private final List<ItemStack> entries;
    private final SimpleContainer icons = new SimpleContainer(PAGE_SIZE);
    private int page;

    PigmeeCreativeMenu(int id, PigmeeServerPlayer actor, List<ItemStack> entries) {
        super(MenuType.GENERIC_9x6, id);
        this.actor = actor; this.entries = entries;
        for (int i = 0; i < PAGE_SIZE; i++) addSlot(new Slot(icons, i, 0, 0) {
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
        // Use vanilla inventory slots so armor acceptance and stack limits remain native.
        for (var slot : actor.inventoryMenu.slots) {
            if (slot.container == actor.getInventory()) addSlot(new Slot(slot.container, slot.getContainerSlot(), 0, 0) {
                @Override public boolean mayPlace(ItemStack stack) { return slot.mayPlace(stack); }
                @Override public boolean mayPickup(Player player) { return slot.mayPickup(player); }
                @Override public int getMaxStackSize() { return slot.getMaxStackSize(); }
                @Override public int getMaxStackSize(ItemStack stack) { return slot.getMaxStackSize(stack); }
                @Override public void setByPlayer(ItemStack stack, ItemStack old) { slot.setByPlayer(stack, old); }
                @Override public void onTake(Player player, ItemStack stack) { slot.onTake(player, stack); }
            });
        }
        fillPage();
    }

    static boolean permitted(PigmeeServerPlayer actor) {
        return actor.variant() == PigmeeVariant.CREATIVE && actor.gameMode.isCreative()
                && actor.isCreative() && actor.isAlive() && !actor.isRemoved() && actor.nativeActionCurrent();
    }
    Component title() { return Component.translatable("screen.pigmeecraft.pigmee_creative_catalog", page + 1, pages()); }
    int pages() { return Math.max(1, (entries.size() + PAGE_SIZE - 1) / PAGE_SIZE); }
    boolean virtual(int slot) { return slot >= 0 && slot < PAGE_SIZE; }
    boolean allows(int slot, int button, ClickType type) {
        if (!permitted(actor)) return false;
        if (!virtual(slot)) return true;
        return !icons.getItem(slot).isEmpty() && (type == ClickType.PICKUP || type == ClickType.QUICK_MOVE || type == ClickType.CLONE);
    }
    void page(int delta) {
        if (!permitted(actor)) return;
        page = net.minecraft.util.Mth.clamp(page + delta, 0, pages() - 1); fillPage();
    }
    private void fillPage() {
        for (int i = 0; i < PAGE_SIZE; i++) {
            int index = page * PAGE_SIZE + i;
            icons.setItem(i, index < entries.size() ? entries.get(index).copy() : ItemStack.EMPTY);
        }
    }
    @Override public boolean stillValid(Player player) { return player == actor && permitted(actor); }
    @Override public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
    @Override public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) { return slot.container != icons && super.canTakeItemForPickAll(stack, slot); }

    @Override public void clicked(int slot, int button, ClickType type, Player player) {
        if (player != actor || !allows(slot, button, type)) return;
        if (!virtual(slot)) { super.clicked(slot, button, type, player); return; }
        var source = entries.get(page * PAGE_SIZE + slot);
        if (!source.isItemEnabled(actor.level().enabledFeatures())) return;
        int maximum = source.getMaxStackSize();
        if (maximum <= 0 || !permitted(actor)) return;
        if (type == ClickType.QUICK_MOVE) { createInInventory(source, maximum); return; }
        var cursor = getCarried();
        if (type == ClickType.CLONE && !cursor.isEmpty()) return;
        if (!cursor.isEmpty() && !ItemStack.isSameItemSameComponents(source, cursor)) return;
        int count = Math.min(maximum, cursor.getCount() + (button == 1 ? 1 : maximum));
        if (permitted(actor)) setCarried(source.copyWithCount(count));
    }

    private void createInInventory(ItemStack source, int maximum) {
        // Native creative slot handling receives only a server-generated catalog stack.
        // Prefer a matching partial stack, then an empty normal inventory slot.
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < actor.inventoryMenu.slots.size(); i++) {
            var slot = actor.inventoryMenu.getSlot(i); var current = slot.getItem();
            if (slot.container != actor.getInventory() || slot.getContainerSlot() >= 36) continue;
            if (pass == 0 ? current.isEmpty() || !ItemStack.isSameItemSameComponents(current, source) || current.getCount() >= maximum : !current.isEmpty()) continue;
            if (!permitted(actor)) return;
            actor.connection.handleSetCreativeModeSlot(new ServerboundSetCreativeModeSlotPacket(i, source.copyWithCount(maximum)));
            return;
        }
    }
}
