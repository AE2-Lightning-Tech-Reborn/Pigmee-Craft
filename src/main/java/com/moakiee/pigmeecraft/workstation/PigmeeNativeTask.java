package com.moakiee.pigmeecraft.workstation;

import com.google.gson.JsonObject;
import java.util.UUID;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

/** One bounded native job per body, with retained terminal diagnostics and no automatic replay. */
final class PigmeeNativeTask {
    final UUID id = UUID.randomUUID();
    final String kind;
    private final int started, budget;
    private String state = "RUNNING";
    private int elapsed, remainingUse;
    private Transfer transfer;
    private final JsonObject details = new JsonObject();

    PigmeeNativeTask(PigmeeServerPlayer actor, String kind, int budget) {
        this.kind = kind; this.budget = budget; started = actor.server.getTickCount(); remainingUse = actor.getUseItemRemainingTicks();
    }
    static PigmeeNativeTask transfer(PigmeeServerPlayer actor, int source, int destination, int amount) {
        var task = new PigmeeNativeTask(actor, "TRANSFER", 1200);
        task.transfer = new Transfer(actor.containerMenu, source, destination, amount);
        task.details.addProperty("source_slot", source); task.details.addProperty("destination_slot", destination); task.details.addProperty("requested_amount", amount);
        return task;
    }
    boolean running() { return state.equals("RUNNING"); }
    String state() { return state; }
    void tick(PigmeeServerPlayer actor, String miningResult) {
        if (!running()) return;
        elapsed = actor.server.getTickCount() - started;
        if (elapsed >= budget) { if (kind.equals("WAIT")) complete(actor); else cancel(actor, "TIMEOUT"); return; }
        switch (kind) {
            case "BREAK" -> {
                if ("broken".equals(miningResult)) complete(actor);
                else if (miningResult == null || !miningResult.equals("breaking")) cancel(actor, "TARGET_CHANGED");
            }
            case "USE" -> {
                if (actor.isUsingItem()) remainingUse = actor.getUseItemRemainingTicks();
                else if (remainingUse <= 1) complete(actor); else cancel(actor, "CANCELED");
            }
            case "TRANSFER" -> {
                var operation = transfer;
                String result = operation.tick(actor); details.addProperty("transferred_amount", operation.transferred);
                if (!running()) return;
                if (result.equals("COMPLETED")) complete(actor);
                else if (!result.equals("RUNNING")) cancel(actor, result);
            }
            default -> { }
        }
    }
    void describe(JsonObject description) { description.entrySet().forEach(entry -> details.add(entry.getKey(), entry.getValue().deepCopy())); }
    void complete(PigmeeServerPlayer actor) { if (running()) finish(actor, "COMPLETED"); }
    void cancel(PigmeeServerPlayer actor, String reason) {
        if (!running()) return;
        if (kind.equals("BREAK")) actor.breaking.cancel();
        if (kind.equals("USE")) actor.stopUsingItem();
        if (transfer != null) { details.addProperty("transferred_amount", transfer.transferred); actor.closeContainer(); }
        finish(actor, reason);
    }
    private void finish(PigmeeServerPlayer actor, String outcome) {
        state = outcome; elapsed = actor.server.getTickCount() - started;
        details.add("main_hand", PigmeeCommandDispatcher.item(actor.getMainHandItem()));
        details.add("off_hand", PigmeeCommandDispatcher.item(actor.getOffhandItem())); transfer = null;
    }
    JsonObject snapshot() {
        var result = PigmeeCommandDispatcher.result(state); result.addProperty("task_id", id.toString()); result.addProperty("kind", kind);
        result.addProperty("elapsed_ticks", elapsed); result.addProperty("budget_ticks", budget); result.add("details", details.deepCopy()); return result;
    }

    static String validateTransfer(PigmeeServerPlayer actor, int source, int destination, int amount) {
        var menu = actor.containerMenu;
        if (menu instanceof PigmeeCreativeMenu) return "UNSUPPORTED_OPERATION";
        if (!menu.getCarried().isEmpty()) return "CURSOR_NOT_EMPTY";
        var from = menu.slots.get(source); var to = menu.slots.get(destination);
        if (source == destination || from.container == to.container && from.getContainerSlot() == to.getContainerSlot()) return "INVALID_REQUEST";
        var stack = from.getItem(); var target = to.getItem();
        if (stack.isEmpty() || stack.getCount() < amount) return "INSUFFICIENT_ITEMS";
        if (!from.mayPickup(actor) || !to.mayPlace(stack) || amount < stack.getCount() && !from.mayPlace(stack)) return "BLOCKED";
        if (!target.isEmpty() && !ItemStack.isSameItemSameComponents(stack, target)) return "TARGET_CHANGED";
        return to.getMaxStackSize(stack) - target.getCount() < amount ? "INSUFFICIENT_CAPACITY" : "COMPLETED";
    }

    private static final class Transfer {
        final AbstractContainerMenu menu;
        final int source, destination, amount;
        final ItemStack original;
        final net.minecraft.world.inventory.Slot sourceSlot, destinationSlot;
        ItemStack expectedSource, expectedDestination, expectedCursor;
        int stage, transferred;
        Transfer(AbstractContainerMenu menu, int source, int destination, int amount) {
            this.menu = menu; this.source = source; this.destination = destination; this.amount = amount;
            sourceSlot = menu.slots.get(source); destinationSlot = menu.slots.get(destination);
            original = menu.slots.get(source).getItem().copy(); capture();
        }
        void capture() {
            expectedSource = sourceSlot.getItem().copy(); expectedDestination = destinationSlot.getItem().copy(); expectedCursor = menu.getCarried().copy();
        }
        String tick(PigmeeServerPlayer actor) {
            if (actor.containerMenu != menu || !menu.stillValid(actor) || !PigmeeCommandDispatcher.menuInReach(actor)
                    || menu.slots.size() <= Math.max(source, destination) || menu.slots.get(source) != sourceSlot || menu.slots.get(destination) != destinationSlot) return "TARGET_CHANGED";
            if (!ItemStack.matches(expectedSource, menu.slots.get(source).getItem()) || !ItemStack.matches(expectedDestination, menu.slots.get(destination).getItem())
                    || !ItemStack.matches(expectedCursor, menu.getCarried())) return "STALE_STATE";
            int slot = stage == 0 || stage == 2 ? source : destination;
            int button = stage == 1 ? 1 : 0;
            menu.clicked(slot, button, ClickType.PICKUP, actor); menu.broadcastChanges();
            int difference = destinationSlot.getItem().getCount() - expectedDestination.getCount();
            if (stage == 1 && ItemStack.isSameItemSameComponents(destinationSlot.getItem(), original) && difference > 0) transferred += difference;
            if (!actor.nativeActionCurrent() || actor.containerMenu != menu) return "STALE_SESSION";
            if (stage == 0) {
                if (!ItemStack.isSameItemSameComponents(menu.getCarried(), original) || menu.getCarried().getCount() != original.getCount()) return "TARGET_CHANGED";
                stage = 1;
            } else if (stage == 1) {
                var destinationStack = destinationSlot.getItem();
                if (difference != 1 || !ItemStack.isSameItemSameComponents(destinationStack, original)
                        || expectedCursor.getCount() - menu.getCarried().getCount() != 1) return "TARGET_CHANGED";
                if (transferred == amount) { if (menu.getCarried().isEmpty()) return "COMPLETED"; stage = 2; }
            } else {
                if (!menu.getCarried().isEmpty()) return "TARGET_CHANGED";
                return "COMPLETED";
            }
            capture(); return "RUNNING";
        }
    }
}
