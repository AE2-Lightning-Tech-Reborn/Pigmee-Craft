package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import java.math.BigInteger;
import java.util.Objects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

public final class PigmeeTankBlockEntity extends PigmeeAccountBlockEntity {
    public static final int CAPACITY = 8192 * 1000;
    private FluidStack storedType = FluidStack.EMPTY;
    private final TankResourceHandler resourceHandler = new TankResourceHandler();

    public PigmeeTankBlockEntity(BlockPos pos, BlockState state) {
        super(PigmeeBlockEntities.PIGMEE_TANK.get(), pos, state, new PigmeeBankLedger(CAPACITY));
    }

    public static boolean isFluidContainer(ItemStack stack) {
        return !stack.isEmpty() && ItemAccess.forStack(stack).oneByOne().getCapability(Capabilities.Fluid.ITEM) != null;
    }

    public ResourceHandler<FluidResource> resourceHandler() {
        return resourceHandler;
    }

    public FluidStack storedType() { return storedType.copy(); }
    public int getTanks() { return 1; }
    public int getTankCapacity(int tank) { return CAPACITY; }
    public FluidStack getFluidInTank(int tank) {
        return storedType.isEmpty() ? FluidStack.EMPTY : storedType.copyWithAmount(available().intValueExact());
    }
    public boolean isFluidValid(int tank, FluidStack stack) {
        return !stack.isEmpty() && (storedType.isEmpty() || FluidStack.isSameFluidSameComponents(storedType, stack));
    }

    public int fill(FluidStack resource, boolean execute) {
        if (resource.isEmpty() || !isFluidValid(0, resource) || settled.signum() != 0
                || level == null || level.isClientSide() || isRemoved()) return 0;
        principalUnits();
        int accepted = ledger.roomUpTo(resource.getAmount());
        if (accepted > 0 && execute) {
            ledger.deposit(accepted, now(), PigmeeCommonConfig.bankTimeScaleTicks());
            storedType = resource.copyWithAmount(1);
            accountChanged();
        }
        return accepted;
    }

    public FluidStack drain(FluidStack resource, boolean execute) {
        if (resource.isEmpty() || !FluidStack.isSameFluidSameComponents(storedType, resource)) return FluidStack.EMPTY;
        return drain(resource.getAmount(), execute);
    }

    public FluidStack drain(int maxDrain, boolean execute) {
        if (storedType.isEmpty() || level == null || level.isClientSide() || isRemoved()) return FluidStack.EMPTY;
        int amount = extractAmount(maxDrain, execute);
        if (amount == 0) return FluidStack.EMPTY;
        FluidStack result = storedType.copyWithAmount(amount);
        if (execute) {
            clearTypeIfEmpty();
            accountChanged();
        }
        return result;
    }

    private final class TankResourceHandler extends SnapshotJournal<FluidStack> implements ResourceHandler<FluidResource> {
        private FluidStack staged;
        private int pendingDelta;
        private FluidStack pendingType = FluidStack.EMPTY;

        private FluidStack current() {
            return staged != null ? staged : getFluidInTank(0);
        }

        @Override
        protected FluidStack createSnapshot() {
            if (staged == null) {
                staged = getFluidInTank(0).copy();
                pendingDelta = 0;
                pendingType = storedType.copy();
            }
            return staged.copy();
        }

        @Override
        protected void revertToSnapshot(FluidStack snapshot) {
            staged = snapshot.copy();
        }

        @Override
        protected void onRootCommit(FluidStack original) {
            FluidStack target = staged;
            staged = null;
            if (target == null) return;
            int before = original.getAmount();
            int after = target.getAmount();
            if (after > before && !target.isEmpty()) {
                fill(target.copyWithAmount(after - before), true);
            } else if (after < before && !original.isEmpty()) {
                drain(original.copyWithAmount(before - after), true);
            }
        }

        @Override
        public int size() {
            return 1;
        }

        @Override
        public FluidResource getResource(int index) {
            Objects.checkIndex(index, 1);
            FluidStack fluid = current();
            return fluid.isEmpty() ? FluidResource.EMPTY : FluidResource.of(fluid);
        }

        @Override
        public long getAmountAsLong(int index) {
            Objects.checkIndex(index, 1);
            return current().getAmount();
        }

        @Override
        public long getCapacityAsLong(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            return CAPACITY;
        }

        @Override
        public boolean isValid(int index, FluidResource resource) {
            Objects.checkIndex(index, 1);
            if (resource.isEmpty()) return false;
            FluidStack cur = current();
            return cur.isEmpty() || resource.matches(cur);
        }

        @Override
        public int insert(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            if (resource.isEmpty() || amount <= 0 || settled.signum() != 0
                    || level == null || level.isClientSide() || isRemoved()) return 0;
            FluidStack cur = current();
            if (!cur.isEmpty() && !resource.matches(cur)) return 0;
            int room = Math.max(0, CAPACITY - cur.getAmount());
            if (staged == null) {
                principalUnits();
                room = Math.min(room, ledger.roomUpTo(amount));
            }
            int accepted = Math.min(amount, room);
            if (accepted <= 0) return 0;
            updateSnapshots(transaction);
            staged = resource.toStack(staged.getAmount() + accepted);
            return accepted;
        }

        @Override
        public int extract(int index, FluidResource resource, int amount, TransactionContext transaction) {
            Objects.checkIndex(index, 1);
            if (resource.isEmpty() || amount <= 0
                    || level == null || level.isClientSide() || isRemoved()) return 0;
            FluidStack cur = current();
            if (cur.isEmpty() || !resource.matches(cur)) return 0;
            int extracted = Math.min(amount, cur.getAmount());
            if (extracted <= 0) return 0;
            updateSnapshots(transaction);
            int remaining = staged.getAmount() - extracted;
            staged = remaining <= 0 ? FluidStack.EMPTY : staged.copyWithAmount(remaining);
            return extracted;
        }
    }

    @Override protected void clearTypeIfEmpty() { if (!hasFunds()) storedType = FluidStack.EMPTY; }

    @Override protected void saveAccountTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAccountTag(tag, registries);
        if (!storedType.isEmpty()) {
            FluidStack.CODEC.encodeStart(registries.createSerializationContext(NbtOps.INSTANCE), storedType)
                    .result().ifPresent(encoded -> tag.put("StoredFluid", encoded));
        }
    }

    @Override protected void loadAccountTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAccountTag(tag, registries);
        storedType = tag.getCompound("StoredFluid")
                .flatMap(ct -> FluidStack.CODEC.parse(registries.createSerializationContext(NbtOps.INSTANCE), ct).result())
                .orElse(FluidStack.EMPTY);
        if (!storedType.isEmpty()) storedType.setAmount(1);
        settled = settled.min(BigInteger.valueOf(CAPACITY));
    }

    @Override public Component getDisplayName() { return Component.translatable("block.pigmeecraft.pigmee_tank"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PigmeeBankMenu(id, inventory, this);
    }
}
