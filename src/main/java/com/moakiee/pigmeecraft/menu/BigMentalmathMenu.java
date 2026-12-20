package com.moakiee.pigmeecraft.menu;

import com.moakiee.ae2lt.item.ClosedLoopPatternItem;
import com.moakiee.ae2lt.logic.tianshu.TianshuFunctionProfile;
import com.moakiee.ae2lt.logic.tianshu.loop.ClosedLoopPatternPayload;
import com.moakiee.ae2lt.registry.ModItems;
import com.moakiee.pigmeecraft.blockentity.BigPigmeeMentalmathUnitBlockEntity;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.DataSlot;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Paginated withdrawal of paid patterns. New patterns go through the Tianshu terminal's validator. */
public final class BigMentalmathMenu extends AbstractContainerMenu {
    public static final MenuType<BigMentalmathMenu> TYPE = new MenuType<>(
            (id, inventory) -> new BigMentalmathMenu(id, inventory, null), FeatureFlags.DEFAULT_FLAGS);
    public static final int PAGE_SIZE = TianshuFunctionProfile.PATTERNS_PER_CLOSED_LOOP_STORAGE;
    private final BigPigmeeMentalmathUnitBlockEntity host;
    private final SimpleContainer display = new SimpleContainer(PAGE_SIZE);
    private final ClosedLoopPatternPayload[] shown = new ClosedLoopPatternPayload[PAGE_SIZE];
    private final DataSlot page = DataSlot.standalone();
    private final DataSlot count = DataSlot.standalone();

    public BigMentalmathMenu(int id, Inventory inventory, BigPigmeeMentalmathUnitBlockEntity host) {
        super(TYPE, id);
        this.host = host;
        addDataSlot(page);
        addDataSlot(count);
        for (int i = 0; i < PAGE_SIZE; i++) {
            addSlot(new Slot(display, i, 8 + i % 9 * 18, 24 + i / 9 * 18) {
                @Override public boolean mayPlace(ItemStack stack) { return false; }
                @Override public boolean mayPickup(Player player) { return false; }
            });
        }
        for (int i = 0; i < 27; i++) addSlot(new Slot(inventory, i + 9, 8 + i % 9 * 18, 119 + i / 9 * 18));
        for (int i = 0; i < 9; i++) addSlot(new Slot(inventory, i, 8 + i * 18, 177));
        refresh();
    }

    public int page() { return page.get(); }
    public int pages() { return Math.max(1, Math.ceilDiv(count.get(), PAGE_SIZE)); }

    private void refresh() {
        if (host == null) return;
        var patterns = host.getClosedLoopPatternRepository();
        count.set(patterns.size());
        page.set(Math.min(page(), pages() - 1));
        var item = (ClosedLoopPatternItem) ModItems.CLOSED_LOOP_PATTERN.get();
        for (int i = 0; i < PAGE_SIZE; i++) {
            var payload = patterns.get(page() * PAGE_SIZE + i);
            if (shown[i] == payload) continue;
            shown[i] = payload;
            display.setItem(i, payload == null ? ItemStack.EMPTY : item.createStack(payload, host.getLevel().registryAccess()));
        }
    }

    @Override public void broadcastChanges() {
        refresh();
        super.broadcastChanges();
    }

    @Override public boolean stillValid(Player player) {
        return host == null || !host.isRemoved() && player.level() == host.getLevel()
                && player.level().getBlockEntity(host.getBlockPos()) == host
                && host.getBlockPos().distToCenterSqr(player.position()) <= 64;
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (host == null || !stillValid(player) || (button != 0 && button != 1)) return false;
        page.set(Math.clamp(page() + (button == 0 ? -1 : 1), 0, pages() - 1));
        broadcastChanges();
        return true;
    }

    @Override public void clicked(int slot, int button, ContainerInput action, Player player) {
        if (!stillValid(player)) return;
        if (slot >= 0 && slot < PAGE_SIZE) {
            if (getCarried().isEmpty() && (action == ContainerInput.PICKUP || action == ContainerInput.QUICK_MOVE)) {
                quickMoveStack(player, slot);
            }
            return;
        }
        super.clicked(slot, button, action, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (host == null || !stillValid(player) || index < 0 || index >= PAGE_SIZE) return ItemStack.EMPTY;
        var patterns = host.getClosedLoopPatternRepository();
        var payload = shown[index];
        // Another viewer may already have taken it. Never remove the next entry in its place.
        if (payload == null || patterns.get(page() * PAGE_SIZE + index) != payload) return ItemStack.EMPTY;
        var result = display.getItem(index).copy();
        if (result.isEmpty() || !moveItemStackTo(result.copy(), PAGE_SIZE, slots.size(), true)) return ItemStack.EMPTY;
        patterns.remove(payload);
        host.closedLoopPatternsChanged();
        broadcastChanges();
        return result;
    }
}
