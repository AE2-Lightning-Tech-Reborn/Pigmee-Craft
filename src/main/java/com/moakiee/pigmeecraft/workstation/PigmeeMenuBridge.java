package com.moakiee.pigmeecraft.workstation;

import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

/** Native menus remain owned by the proxy; clicks contain no client item stacks. */
final class PigmeeMenuBridge {
    private final PigmeeControlLeases.Lease lease;
    private AbstractContainerMenu menu;
    private UUID generation = UUID.randomUUID();
    private boolean visible;
    private int revision;
    private List<PigmeeMenuStatePacket.SlotView> slots = List.of();
    private ItemStack carried = ItemStack.EMPTY;
    PigmeeMenuBridge(PigmeeControlLeases.Lease lease) { this.lease = lease; }
    boolean visible() { return visible; }
    boolean adopt() {
        if (lease.actor.containerMenu == lease.actor.inventoryMenu) return false;
        bind(lease.actor.containerMenu); return true;
    }
    void inventory() { lease.actor.closeContainer(); bind(lease.actor.inventoryMenu); }
    private void bind(AbstractContainerMenu next) {
        if (!lease.actor.nativeActionCurrent()) return;
        if (next.slots.size() > PigmeeMenuStatePacket.MAX_SLOTS) { close(); lease.actionResult = "container_unavailable"; return; }
        lease.actor.clearControlInput(); lease.actor.stopUsingItem(); lease.actor.breaking.cancel();
        menu = next; generation = UUID.randomUUID(); revision = 0; visible = true; slots = List.of(); carried = ItemStack.EMPTY;
        refresh();
    }
    void close() {
        visible = false; menu = null; generation = UUID.randomUUID(); revision = 0; slots = List.of(); carried = ItemStack.EMPTY;
        lease.actor.closeContainer();
    }
    boolean refresh() {
        if (!visible) return false;
        var observed = menu;
        if (observed.slots.size() > PigmeeMenuStatePacket.MAX_SLOTS) { close(); lease.actionResult = "container_unavailable"; return true; }
        if (lease.actor.containerMenu != observed || !observed.stillValid(lease.actor)) { close(); return true; }
        if (!visible || menu != observed) return true;
        var next = observed.slots.stream().map(slot -> new PigmeeMenuStatePacket.SlotView(slot.getItem().copy(),
                slot.container == lease.actor.getInventory() ? slot.getContainerSlot() : -1)).toList();
        if (!visible || menu != observed) return true;
        boolean changed = next.size() != slots.size() || !ItemStack.matches(observed.getCarried(), carried);
        if (!changed) for (int i = 0; i < next.size(); i++) {
            if (next.get(i).inventoryIndex() != slots.get(i).inventoryIndex()
                    || !ItemStack.matches(next.get(i).stack(), slots.get(i).stack())) { changed = true; break; }
        }
        if (changed) {
            slots = next; carried = observed.getCarried().copy();
            if (revision == Integer.MAX_VALUE) { generation = UUID.randomUUID(); revision = 0; } else revision++;
        }
        return changed;
    }
    boolean accepts(PigmeeMenuClickPacket request) {
        if (!visible || !generation.equals(request.menuToken()) || request.revision() != revision) return false;
        if (request.clickType() < 0 || request.clickType() >= ClickType.values().length) return false;
        var type = ClickType.values()[request.clickType()];
        if (request.slot() < 0 || request.slot() >= menu.slots.size()) {
            if (request.slot() != -999 || type != ClickType.PICKUP) return false;
        }
        return switch (type) {
            case PICKUP, QUICK_MOVE, THROW, PICKUP_ALL -> request.button() == 0 || request.button() == 1;
            case SWAP -> request.button() >= 0 && request.button() <= 8 || request.button() == 40;
            case CLONE -> request.button() == 2 && lease.actor.isCreative();
            default -> false;
        };
    }
    void click(PigmeeMenuClickPacket request) {
        var observed = menu;
        observed.clicked(request.slot(), request.button(), ClickType.values()[request.clickType()], lease.actor);
        if (!visible || menu != observed) return;
        if (!lease.actor.nativeActionCurrent()) { close(); return; }
        observed.broadcastChanges(); refresh();
    }
    PigmeeMenuStatePacket snapshot() {
        return new PigmeeMenuStatePacket(lease.token, generation, visible, revision,
                visible ? lease.actor.menuTitle() : Component.empty(), slots, carried.copy());
    }
}
