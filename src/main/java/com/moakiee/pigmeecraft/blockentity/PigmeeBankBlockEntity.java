package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import java.math.BigInteger;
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

public final class PigmeeBankBlockEntity extends PigmeeAccountBlockEntity {
    // Already exchanged. Never apply the bank's ordinary withdrawal fee to these again.
    private BigInteger bigPayout = BigInteger.ZERO;
    private ItemStack storedType = ItemStack.EMPTY;
    // The previous bank had a staging slot. Preserve its contents without charging a fee on upgrade.
    private ItemStack legacyInput = ItemStack.EMPTY;

    public PigmeeBankBlockEntity(BlockPos pos, BlockState state) {
        super(PigmeeBlockEntities.PIGMEE_BANK.get(), pos, state, new PigmeeBankLedger());
    }

    public ItemStack storedType() { return storedType.copy(); }
    @Override public boolean hasFunds() { return super.hasFunds() || bigPayout.signum() > 0; }
    @Override public boolean hasContents() { return hasFunds() || !legacyInput.isEmpty(); }
    @Override protected boolean hasPendingOutput() { return !legacyInput.isEmpty() || bigPayout.signum() > 0; }
    public boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && settled.signum() == 0
                && (storedType.isEmpty() || ItemStack.isSameItemSameComponents(storedType, stack))
                && (legacyInput.isEmpty() || ItemStack.isSameItemSameComponents(legacyInput, stack));
    }

    /** Takes ownership of the stack only after the account accepted it. */
    public boolean deposit(ItemStack stack) {
        if (!deposit(stack, stack.getCount(), false)) return false;
        stack.setCount(0);
        return true;
    }

    /** Called by the insert-only ME capability. The supplied stack is a key, never an item source. */
    public long insertMentalmath(long amount, boolean simulate) {
        if (!PigmeeCompat.hasExactCpu()) return 0;
        return deposit(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.toStack(), amount, simulate) ? amount : 0;
    }

    private boolean deposit(ItemStack stack, long amount, boolean simulate) {
        if (amount <= 0 || level == null || level.isClientSide() || isRemoved() || !accepts(stack)) return false;
        if (simulate) return true;
        principalUnits();
        if (!ledger.deposit(amount, now(), PigmeeCommonConfig.bankTimeScaleTicks())) return false;
        storedType = stack.copyWithCount(1);
        exchangeUnits();
        accountChanged();
        return true;
    }

    private void exchangeUnits() {
        if (PigmeeCompat.hasExactCpu() && storedType.is(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.asItem())) {
            bigPayout = bigPayout.add(ledger.exchangePrincipal(Long.MAX_VALUE));
        }
    }

    public ItemStack outputStack() {
        if (!legacyInput.isEmpty()) return legacyInput.copy();
        if (bigPayout.signum() > 0 && PigmeeCompat.hasExactCpu()) {
            ItemStack result = Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.toStack();
            result.setCount(bigPayout.min(BigInteger.valueOf(result.getMaxStackSize())).intValueExact());
            return result;
        }
        if (storedType.isEmpty()) return ItemStack.EMPTY;
        int count = available().min(BigInteger.valueOf(storedType.getMaxStackSize())).intValue();
        return count == 0 ? ItemStack.EMPTY : storedType.copyWithCount(count);
    }

    public ItemStack extract(int amount) {
        if (level == null || level.isClientSide() || isRemoved() || amount <= 0) return ItemStack.EMPTY;
        if (!legacyInput.isEmpty()) {
            ItemStack result = legacyInput.split(amount);
            clearTypeIfEmpty();
            accountChanged();
            return result;
        }
        if (bigPayout.signum() > 0 && PigmeeCompat.hasExactCpu()) {
            ItemStack result = outputStack();
            result.setCount(Math.min(amount, result.getCount()));
            bigPayout = bigPayout.subtract(BigInteger.valueOf(result.getCount()));
            clearTypeIfEmpty();
            accountChanged();
            return result;
        }
        int count = extractAmount(amount, true);
        if (count == 0) return ItemStack.EMPTY;
        ItemStack result = storedType.copyWithCount(count);
        clearTypeIfEmpty();
        accountChanged();
        return result;
    }

    @Override protected void clearTypeIfEmpty() {
        if (!hasFunds()) storedType = ItemStack.EMPTY;
    }

    @Override protected void saveAccountTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAccountTag(tag, registries);
        if (bigPayout.signum() > 0) tag.putString("BigPayout", bigPayout.toString());
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        if (!storedType.isEmpty()) {
            ItemStack.CODEC.encodeStart(ops, storedType).result().ifPresent(encoded -> tag.put("StoredType", encoded));
        }
        if (!legacyInput.isEmpty()) {
            ItemStack.CODEC.encodeStart(ops, legacyInput).result().ifPresent(encoded -> tag.put("Input", encoded));
        }
    }

    @Override protected void loadAccountTag(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAccountTag(tag, registries);
        bigPayout = nonnegative(tag.getStringOr("BigPayout", "0"));
        var ops = registries.createSerializationContext(NbtOps.INSTANCE);
        storedType = tag.getCompound("StoredType")
                .flatMap(ct -> ItemStack.CODEC.parse(ops, ct).result())
                .orElse(ItemStack.EMPTY);
        if (!storedType.isEmpty()) storedType.setCount(1);
        legacyInput = tag.getCompound("Input")
                .flatMap(ct -> ItemStack.CODEC.parse(ops, ct).result())
                .orElse(ItemStack.EMPTY);
        exchangeUnits();
    }

    @Override public Component getDisplayName() { return Component.translatable("block.pigmeecraft.pigmee_bank"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PigmeeBankMenu(id, inventory, this);
    }
}
