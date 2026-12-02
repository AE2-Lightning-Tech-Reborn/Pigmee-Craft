package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.Nullable;

public final class PigmeeTankBlockEntity extends PigmeeAccountBlockEntity implements IFluidHandler {
    public static final int CAPACITY = 8192 * 1000;
    private FluidStack storedType = FluidStack.EMPTY;
    private LazyOptional<IFluidHandler> fluidCapability = LazyOptional.of(() -> this);

    public PigmeeTankBlockEntity(BlockPos pos, BlockState state) {
        super(PigmeeBlockEntities.PIGMEE_TANK.get(), pos, state, new PigmeeBankLedger(CAPACITY));
    }
    public FluidStack storedType() { return storedType.copy(); }
    @Override public int getTanks() { return 1; }
    @Override public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (capability == ForgeCapabilities.FLUID_HANDLER) return fluidCapability.cast();
        return super.getCapability(capability, side);
    }
    @Override public void invalidateCaps() {
        super.invalidateCaps();
        fluidCapability.invalidate();
    }
    @Override public void reviveCaps() {
        super.reviveCaps();
        fluidCapability = LazyOptional.of(() -> this);
    }
    @Override public int getTankCapacity(int tank) { return CAPACITY; }
    @Override public FluidStack getFluidInTank(int tank) {
        if (storedType.isEmpty()) return FluidStack.EMPTY;
        var result = storedType.copy();
        result.setAmount(available().intValueExact());
        return result;
    }
    @Override public boolean isFluidValid(int tank, FluidStack stack) {
        return !stack.isEmpty() && (storedType.isEmpty() || storedType.isFluidEqual(stack));
    }
    @Override public int fill(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !isFluidValid(0, resource) || settled.signum() != 0
                || level == null || level.isClientSide || isRemoved()) return 0;
        principalUnits();
        int accepted = ledger.roomUpTo(resource.getAmount());
        if (accepted > 0 && action.execute()) {
            ledger.deposit(accepted, now(), PigmeeCommonConfig.bankTimeScaleTicks());
            storedType = resource.copy();
            storedType.setAmount(1);
            accountChanged();
        }
        return accepted;
    }
    @Override public FluidStack drain(FluidStack resource, FluidAction action) {
        if (resource.isEmpty() || !storedType.isFluidEqual(resource)) return FluidStack.EMPTY;
        return drain(resource.getAmount(), action);
    }
    @Override public FluidStack drain(int maxDrain, FluidAction action) {
        if (storedType.isEmpty() || level == null || level.isClientSide || isRemoved()) return FluidStack.EMPTY;
        int amount = extractAmount(maxDrain, action.execute());
        if (amount == 0) return FluidStack.EMPTY;
        FluidStack result = storedType.copy();
        result.setAmount(amount);
        if (action.execute()) {
            clearTypeIfEmpty();
            accountChanged();
        }
        return result;
    }
    @Override protected void clearTypeIfEmpty() { if (!hasFunds()) storedType = FluidStack.EMPTY; }
    @Override protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.put("StoredFluid", storedType.writeToNBT(new CompoundTag()));
    }
    @Override public void load(CompoundTag tag) {
        super.load(tag);
        storedType = FluidStack.loadFluidStackFromNBT(tag.getCompound("StoredFluid"));
        if (!storedType.isEmpty()) storedType.setAmount(1);
        settled = settled.min(java.math.BigInteger.valueOf(CAPACITY));
    }
    @Override public Component getDisplayName() { return Component.translatable("block.pigmeecraft.pigmee_tank"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PigmeeBankMenu(id, inventory, this);
    }
}
