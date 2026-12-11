package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration;
import java.util.List;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** Native menus remain owned by the proxy; clicks contain no client item stacks. */
final class PigmeeMenuBridge {
    private final PigmeeControlLeases.Lease lease;
    private AbstractContainerMenu menu;
    private UUID generation = UUID.randomUUID();
    private boolean visible;
    private int revision;
    private int replySequence = -1, replyStatus;
    private List<PigmeeMenuStatePacket.SlotView> slots = List.of();
    private List<Slot> nativeSlots = List.of();
    private ItemStack carried = ItemStack.EMPTY;
    PigmeeMenuBridge(PigmeeControlLeases.Lease lease) { this.lease = lease; }
    boolean visible() { return visible; }
    UUID generation() { return generation; }
    boolean adopt() {
        if (lease.actor.containerMenu == lease.actor.inventoryMenu) return false;
        return bind(lease.actor.containerMenu);
    }
    void inventory() { lease.actor.closeContainer(); bind(lease.actor.inventoryMenu); }
    void creative(List<ItemStack> entries) {
        if (!PigmeeCreativeMenu.permitted(lease.actor)) return;
        lease.actor.openMenu(new net.minecraft.world.MenuProvider() {
            @Override public Component getDisplayName() { return Component.translatable("screen.pigmeecraft.pigmee_creative_catalog", 1, Math.max(1, (entries.size() + PigmeeCreativeMenu.PAGE_SIZE - 1) / PigmeeCreativeMenu.PAGE_SIZE)); }
            @Override public AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inventory, net.minecraft.world.entity.player.Player player) {
                return player == lease.actor && PigmeeCreativeMenu.permitted(lease.actor) ? new PigmeeCreativeMenu(id, lease.actor, entries) : null;
            }
        });
        adopt();
    }
    boolean creativeVisible() { return visible && menu instanceof PigmeeCreativeMenu; }
    boolean curiosVisible() { return visible && ModList.get().isLoaded("curios") && PigmeeCuriosIntegration.isMenu(menu); }
    boolean pageable() { return creativeVisible() || curiosVisible(); }
    boolean curios() {
        if (!ModList.get().isLoaded("curios")) return false;
        if (curiosVisible()) {
            if (!PigmeeCuriosIntegration.toggleCosmetics(menu)) return false;
            refresh();
            return curiosVisible();
        }
        return PigmeeCuriosIntegration.openMenu(lease.actor) && adopt();
    }
    void page(int delta) {
        if (creativeVisible()) {
            ((PigmeeCreativeMenu) menu).page(delta);
            newGeneration();
        } else if (curiosVisible()) {
            PigmeeCuriosIntegration.page(menu, delta);
        }
        refresh();
    }
    private void newGeneration() {
        generation = UUID.randomUUID(); revision = 0; replySequence = -1; replyStatus = PigmeeMenuStatePacket.NONE;
    }
    private boolean bind(AbstractContainerMenu next) {
        if (!lease.actor.nativeActionCurrent()) return false;
        if (next.slots.size() > PigmeeMenuStatePacket.MAX_SLOTS) { close(); lease.actionResult = "container_unavailable"; return false; }
        lease.actor.clearControlInput(); lease.actor.stopUsingItem(); lease.actor.breaking.cancel();
        menu = next; visible = true; slots = List.of(); nativeSlots = List.of(); carried = ItemStack.EMPTY;
        newGeneration();
        refresh();
        return visible && menu == next && lease.actor.nativeActionCurrent();
    }
    void close() {
        visible = false; menu = null; slots = List.of(); nativeSlots = List.of(); carried = ItemStack.EMPTY;
        newGeneration();
        lease.actor.closeContainer();
    }
    boolean refresh() {
        if (!visible) return false;
        var observed = menu;
        if (observed.slots.size() > PigmeeMenuStatePacket.MAX_SLOTS) { close(); lease.actionResult = "container_unavailable"; return true; }
        if (lease.actor.containerMenu != observed || !observed.stillValid(lease.actor)) { close(); return true; }
        if (!visible || menu != observed) return true;
        boolean layoutChanged = !nativeSlots.equals(observed.slots);
        if (layoutChanged) {
            if (!nativeSlots.isEmpty()) newGeneration();
            nativeSlots = List.copyOf(observed.slots);
        }
        boolean sameSize = observed.slots.size() == slots.size();
        java.util.ArrayList<PigmeeMenuStatePacket.SlotView> next = sameSize ? null : new java.util.ArrayList<>(observed.slots.size());
        // Keep prior captures for unchanged slots; native component equality detects NBT-only edits.
        for (int i = 0; i < observed.slots.size(); i++) {
            var slot = observed.slots.get(i); var stack = slot.getItem();
            int inventoryIndex = slot.container == lease.actor.getInventory() ? slot.getContainerSlot()
                    : observed instanceof PigmeeCreativeMenu creative && creative.virtual(i) ? -2 : -1;
            if (!visible || menu != observed) return true;
            var previous = sameSize ? slots.get(i) : null;
            if (previous != null && previous.inventoryIndex() == inventoryIndex && ItemStack.matches(stack, previous.stack())) {
                if (next != null) next.add(previous);
            } else {
                if (next == null) {
                    next = new java.util.ArrayList<>(observed.slots.size());
                    for (int earlier = 0; earlier < i; earlier++) next.add(slots.get(earlier));
                }
                next.add(new PigmeeMenuStatePacket.SlotView(stack.copy(), inventoryIndex));
            }
        }
        boolean cursorChanged = !ItemStack.matches(observed.getCarried(), carried);
        boolean changed = layoutChanged || next != null || cursorChanged;
        if (changed) {
            if (next != null) slots = List.copyOf(next);
            if (cursorChanged) carried = observed.getCarried().copy();
            if (revision == Integer.MAX_VALUE) newGeneration(); else revision++;
        }
        return changed;
    }
    int validation(PigmeeMenuClickPacket request) {
        if (!visible || !generation.equals(request.menuToken()) || !validClick(request)) return PigmeeMenuStatePacket.REJECTED;
        return request.revision() == revision ? PigmeeMenuStatePacket.ACCEPTED : PigmeeMenuStatePacket.STALE;
    }
    private boolean validClick(PigmeeMenuClickPacket request) {
        if (request.clickType() < 0 || request.clickType() >= ClickType.values().length) return false;
        var type = ClickType.values()[request.clickType()];
        if (menu instanceof PigmeeCreativeMenu creative && !creative.allows(request.slot(), request.button(), type)) return false;
        if (request.slot() < 0 || request.slot() >= menu.slots.size()) {
            if (request.slot() != -999 || type != ClickType.PICKUP && type != ClickType.QUICK_CRAFT) return false;
        }
        return switch (type) {
            case PICKUP, QUICK_MOVE, THROW, PICKUP_ALL -> request.button() == 0 || request.button() == 1;
            case SWAP -> request.button() >= 0 && request.button() <= 8 || request.button() == 40;
            case CLONE -> request.button() == 2 && PigmeeCreativeMenu.permitted(lease.actor);
            case QUICK_CRAFT -> {
                int header = AbstractContainerMenu.getQuickcraftHeader(request.button()), drag = AbstractContainerMenu.getQuickcraftType(request.button());
                yield request.button() >= 0 && request.button() <= 10 && header <= 2 && drag <= 2
                        && (drag != 2 || PigmeeCreativeMenu.permitted(lease.actor))
                        && (header == 1 ? request.slot() >= 0 : request.slot() == -999);
            }
            default -> false;
        };
    }
    void reply(PigmeeMenuClickPacket request, int status) {
        if (request.sequence() >= 0 && generation.equals(request.menuToken())) { replySequence = request.sequence(); replyStatus = status; }
    }
    void click(PigmeeMenuClickPacket request) {
        var observed = menu;
        observed.clicked(request.slot(), request.button(), ClickType.values()[request.clickType()], lease.actor);
        if (!visible || menu != observed) return;
        if (!lease.actor.nativeActionCurrent()) { close(); return; }
        observed.broadcastChanges(); refresh();
    }
    PigmeeMenuStatePacket snapshot() {
        return new PigmeeMenuStatePacket(lease.token, generation, visible, revision, replySequence, replyStatus,
                title(), slots, carried.copy());
    }
    private Component title() {
        if (!visible) return Component.empty();
        if (menu instanceof PigmeeCreativeMenu creative) return creative.title();
        if (curiosVisible()) return PigmeeCuriosIntegration.title(menu);
        return lease.actor.menuTitle().copy();
    }
}
