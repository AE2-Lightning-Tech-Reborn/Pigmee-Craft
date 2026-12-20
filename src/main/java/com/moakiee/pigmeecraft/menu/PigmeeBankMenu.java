package com.moakiee.pigmeecraft.menu;

import com.moakiee.pigmeecraft.blockentity.PigmeeAccountBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import com.moakiee.pigmeecraft.network.PigmeeAccountSyncPacket;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.network.PacketDistributor;

public final class PigmeeBankMenu extends AbstractContainerMenu {
    public static final MenuType<PigmeeBankMenu> TYPE = new MenuType<>(PigmeeBankMenu::new, FeatureFlags.DEFAULT_FLAGS);
    public static final MenuType<PigmeeBankMenu> TANK_TYPE = new MenuType<>(
            (id, inventory) -> new PigmeeBankMenu(id, inventory, null, true), FeatureFlags.DEFAULT_FLAGS);
    private final PigmeeAccountBlockEntity host;
    private final Player owner;
    private final boolean fluid;
    private final SimpleContainer display = new SimpleContainer(2);
    private PigmeeAccountSyncPacket snapshot;

    public PigmeeBankMenu(int id, Inventory inventory) { this(id, inventory, null, false); }
    public PigmeeBankMenu(int id, Inventory inventory, PigmeeBankBlockEntity bank) { this(id, inventory, bank, false); }
    public PigmeeBankMenu(int id, Inventory inventory, PigmeeTankBlockEntity tank) { this(id, inventory, tank, true); }
    private PigmeeBankMenu(int id, Inventory inventory, PigmeeAccountBlockEntity host, boolean fluid) {
        super(fluid ? TANK_TYPE : TYPE, id);
        this.host = host;
        this.owner = inventory.player;
        this.fluid = fluid;
        snapshot = PigmeeAccountSyncPacket.empty(id);
        addSlot(new Slot(display, 0, 20, 36) {
            @Override public boolean isActive() { return !fluid; }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return !fluid && stillValid(player); }
            @Override public boolean allowModification(Player player) { return mayPickup(player); }
            @Override public ItemStack getItem() {
                return host instanceof PigmeeBankBlockEntity bank ? bank.outputStack() : super.getItem();
            }
            @Override public ItemStack remove(int amount) {
                return host instanceof PigmeeBankBlockEntity bank ? bank.extract(amount) : super.remove(amount);
            }
        });
        addSlot(new Slot(display, 1, 212, 36) {
            @Override public boolean isActive() { return !fluid; }
            @Override public boolean mayPlace(ItemStack stack) { return false; }
            @Override public boolean mayPickup(Player player) { return false; }
        });
        for (int row = 0; row < 3; row++) for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column + row * 9 + 9, 44 + column * 18, 152 + row * 18));
        }
        for (int column = 0; column < 9; column++) addSlot(new Slot(inventory, column, 44 + column * 18, 210));
    }

    public boolean isFluid() { return fluid; }
    public PigmeeAccountSyncPacket snapshot() { return snapshot; }
    public void acceptSnapshot(PigmeeAccountSyncPacket packet) { snapshot = packet; }
    public int returnRate() { return snapshot.rate(); }
    public boolean canDiscardDust() { return snapshot.discardDust(); }
    public String principalText() { return quantity(new BigInteger(snapshot.principalUnits()), 3); }
    public String expectedText() { return quantity(new BigInteger(snapshot.balanceUnits()), fluid ? 6 : 3); }
    public String availableText() {
        BigInteger whole = new BigInteger(snapshot.balanceUnits()).divide(PigmeeBankLedger.UNIT);
        return quantity(whole.multiply(PigmeeBankLedger.UNIT), fluid ? 3 : 0);
    }
    private String quantity(BigInteger units, int precision) {
        return new BigDecimal(units, fluid ? 15 : 12).setScale(precision, RoundingMode.DOWN).toPlainString()
                + (fluid ? " B" : "");
    }

    @Override public void broadcastChanges() {
        if (host instanceof PigmeeBankBlockEntity bank) display.setItem(1, bank.storedType());
        super.broadcastChanges();
        if (host != null && owner instanceof ServerPlayer player) {
            var packet = new PigmeeAccountSyncPacket(containerId, host.principalUnits().toString(),
                    host.expectedUnits().toString(), host.returnRate(), host.canDiscardDust(),
                    host instanceof PigmeeBankBlockEntity bank ? bank.storedType() : ItemStack.EMPTY,
                    host instanceof PigmeeTankBlockEntity tank ? tank.storedType() : FluidStack.EMPTY);
            if (!packet.sameValues(snapshot)) {
                snapshot = packet;
                PacketDistributor.sendToPlayer(player, packet);
            }
        }
    }

    @Override public boolean stillValid(Player player) {
        return host == null || (!host.isRemoved() && host.getLevel() == player.level()
                && player.level().getBlockEntity(host.getBlockPos()) == host
                && host.getBlockPos().distToCenterSqr(player.position()) <= 64);
    }

    @Override public boolean clickMenuButton(Player player, int button) {
        if (host == null || !stillValid(player)) return false;
        if (button == 2) host.discardDust();
        else if (host instanceof PigmeeTankBlockEntity tank && (button == 0 || button == 1)) {
            var access = getCarried().isEmpty()
                    ? ItemAccess.forPlayerInteraction(player, net.minecraft.world.InteractionHand.MAIN_HAND)
                    : player.hasInfiniteMaterials() ? ItemAccess.forInfiniteMaterials(player, getCarried())
                    : ItemAccess.forPlayerCursor(player, this);
            transferContainer(access, player, tank, button == 0);
        } else return false;
        broadcastChanges();
        return true;
    }

    private static boolean transferContainer(ItemAccess access, Player player,
            PigmeeTankBlockEntity tank, boolean deposit) {
        var container = access.oneByOne().getCapability(Capabilities.Fluid.ITEM);
        if (container == null) return false;
        var moved = ResourceHandlerUtil.moveFirst(deposit ? container : tank.resourceHandler(),
                deposit ? tank.resourceHandler() : container, resource -> true, Integer.MAX_VALUE, null);
        if (moved == null) return false;
        FluidUtil.triggerSoundAndGameEvent(moved.resource(), player.level(), Vec3.atCenterOf(tank.getBlockPos()), player, !deposit);
        return true;
    }

    @Override public void clicked(int slot, int button, ContainerInput action, Player player) {
        if (!stillValid(player)) return;
        // Vanilla number-key swapping assigns a virtual output without calling remove(). Handle it explicitly.
        if (slot == 0 && action == ContainerInput.SWAP && host instanceof PigmeeBankBlockEntity bank) {
            if (button >= 0 && button < 9 || button == 40) {
                ItemStack target = player.getInventory().getItem(button);
                ItemStack offered = bank.outputStack();
                if (!offered.isEmpty() && target.isEmpty()) {
                    player.getInventory().setItem(button, bank.extract(offered.getCount()));
                }
            }
            return;
        }
        super.clicked(slot, button, action, player);
    }

    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (host == null || !stillValid(player) || index < 0 || index >= slots.size() || index == 1) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack original = slot.getItem().copy();
        if (host instanceof PigmeeTankBlockEntity tank && index >= 2) {
            transferContainer(ItemAccess.forPlayerSlot(player, slot.getContainerSlot()), player, tank,
                    !FluidUtil.getFirstStackContained(slot.getItem()).isEmpty());
            // One container operation per click; do not repeatedly swap filled/empty containers.
            return ItemStack.EMPTY;
        }
        if (!(host instanceof PigmeeBankBlockEntity bank)) return ItemStack.EMPTY;
        if (index == 0) {
            ItemStack remaining = original.copy();
            if (!moveItemStackTo(remaining, 2, slots.size(), true)) return ItemStack.EMPTY;
            bank.extract(original.getCount() - remaining.getCount());
        } else {
            if (!bank.deposit(slot.getItem())) return ItemStack.EMPTY;
            slot.setByPlayer(ItemStack.EMPTY);
        }
        slot.setChanged();
        return original;
    }
}
