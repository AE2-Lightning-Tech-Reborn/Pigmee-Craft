package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import com.moakiee.pigmeecraft.menu.PigmeeBankMenu;
import com.moakiee.pigmeecraft.registry.PigmeeBlockEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

public final class PigmeeBankBlockEntity extends PigmeeAccountBlockEntity {
    private ItemStack storedType = ItemStack.EMPTY;
    // The previous bank had a staging slot. Preserve its contents without charging a fee on upgrade.
    private ItemStack legacyInput = ItemStack.EMPTY;

    public PigmeeBankBlockEntity(BlockPos pos, BlockState state) {
        super(PigmeeBlockEntities.PIGMEE_BANK.get(), pos, state, new PigmeeBankLedger());
    }

    public ItemStack storedType() { return storedType.copy(); }
    @Override public boolean hasContents() { return hasFunds() || !legacyInput.isEmpty(); }
    public boolean accepts(ItemStack stack) {
        return !stack.isEmpty() && settled.signum() == 0
                && (storedType.isEmpty() || ItemStack.isSameItemSameComponents(storedType, stack))
                && (legacyInput.isEmpty() || ItemStack.isSameItemSameComponents(legacyInput, stack));
    }

    /** Takes ownership of the stack only after the account accepted it. */
    public boolean deposit(ItemStack stack) {
        if (level == null || level.isClientSide || isRemoved() || !accepts(stack)) return false;
        principalUnits();
        if (!ledger.deposit(stack.getCount(), now(), PigmeeCommonConfig.bankTimeScaleTicks())) return false;
        storedType = stack.copyWithCount(1);
        stack.setCount(0);
        accountChanged();
        return true;
    }

    public ItemStack outputStack() {
        if (!legacyInput.isEmpty()) return legacyInput.copy();
        if (storedType.isEmpty()) return ItemStack.EMPTY;
        int count = available().min(java.math.BigInteger.valueOf(storedType.getMaxStackSize())).intValue();
        return count == 0 ? ItemStack.EMPTY : storedType.copyWithCount(count);
    }

    public ItemStack extract(int amount) {
        if (level == null || level.isClientSide || isRemoved() || amount <= 0) return ItemStack.EMPTY;
        if (!legacyInput.isEmpty()) {
            ItemStack result = legacyInput.split(amount);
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

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!storedType.isEmpty()) tag.put("StoredType", storedType.save(registries));
        if (!legacyInput.isEmpty()) tag.put("Input", legacyInput.save(registries));
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        storedType = ItemStack.parseOptional(registries, tag.getCompound("StoredType"));
        if (!storedType.isEmpty()) storedType.setCount(1);
        legacyInput = ItemStack.parseOptional(registries, tag.getCompound("Input"));
    }
    @Override public Component getDisplayName() { return Component.translatable("block.pigmeecraft.pigmee_bank"); }
    @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new PigmeeBankMenu(id, inventory, this);
    }
}
