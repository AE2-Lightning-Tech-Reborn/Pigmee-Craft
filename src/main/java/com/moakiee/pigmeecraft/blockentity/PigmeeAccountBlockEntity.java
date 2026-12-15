package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import java.math.BigInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Shared accounting and persistence for the item bank and fluid tank. */
public abstract class PigmeeAccountBlockEntity extends BlockEntity implements MenuProvider {
    protected final PigmeeBankLedger ledger;
    protected BigInteger settled = BigInteger.ZERO;
    private ListTag legacyDeposits;

    protected PigmeeAccountBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state,
            PigmeeBankLedger ledger) {
        super(type, pos, state);
        this.ledger = ledger;
    }

    protected long now() { return level == null ? 0 : level.getGameTime(); }
    public BigInteger principalUnits() { migrateLegacy(); return ledger.principalUnits(); }
    public BigInteger expectedUnits() {
        migrateLegacy();
        return ledger.balanceUnits(now()).add(settled.multiply(PigmeeBankLedger.UNIT));
    }
    public BigInteger available() { return expectedUnits().divide(PigmeeBankLedger.UNIT); }
    public int returnRate() { migrateLegacy(); return ledger.rateTenThousandthsPercent(now()); }
    public boolean hasFunds() { return principalUnits().signum() > 0 || settled.signum() > 0; }
    public boolean hasContents() { return hasFunds(); }
    public boolean canDiscardDust() { migrateLegacy(); return settled.signum() == 0 && ledger.isDust(); }
    public boolean discardDust() {
        if (level == null || level.isClientSide || !canDiscardDust()) return false;
        ledger.clear();
        clearTypeIfEmpty();
        accountChanged();
        return true;
    }

    protected int extractAmount(int requested, boolean execute) {
        if (requested <= 0) return 0;
        migrateLegacy();
        int fromSettled = settled.min(BigInteger.valueOf(requested)).intValue();
        int remaining = requested - fromSettled;
        int fromLedger = execute ? ledger.withdraw(remaining, now()) : ledger.availableUpTo(remaining, now());
        if (execute) {
            settled = settled.subtract(BigInteger.valueOf(fromSettled));
        }
        return fromSettled + fromLedger;
    }

    protected abstract void clearTypeIfEmpty();
    protected void accountChanged() {
        setChanged();
        if (level != null && !level.isClientSide) {
            level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
        }
    }

    protected boolean hasPendingOutput() { return false; }

    /** Breaking settles once, into the dropped block item instead of spawning unbounded entities. */
    public ItemStack settledDrop() {
        ItemStack stack = new ItemStack(getBlockState().getBlock());
        if (level == null) return stack;
        CompoundTag data = saveWithoutMetadata(level.registryAccess());
        var payout = available();
        if (payout.signum() == 0 && !hasPendingOutput()) return stack;
        data.remove("Ledger");
        data.remove("Deposits");
        data.putString("Payout", payout.toString());
        BlockItem.setBlockEntityData(stack, getType(), data);
        return stack;
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        migrateLegacy();
        tag.putString("Payout", settled.toString());
        if (legacyDeposits != null) {
            // A detached BE has no clock yet. Never mask the old deposits with an empty ledger.
            tag.put("Deposits", legacyDeposits.copy());
            return;
        }
        var snapshot = ledger.snapshot();
        CompoundTag data = new CompoundTag();
        data.putString("Principal", snapshot.principalUnits().toString());
        data.putString("RateNumerator", snapshot.rateNumerator().toString());
        data.putString("RateDenominator", snapshot.rateDenominator().toString());
        data.putLong("Time", snapshot.anchorTime());
        data.putLong("Scale", snapshot.timeScaleTicks());
        tag.put("Ledger", data);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ledger.clear();
        legacyDeposits = null;
        settled = tag.contains("Payout", Tag.TAG_STRING) ? nonnegative(tag.getString("Payout"))
                : BigInteger.valueOf(Math.max(0, tag.getInt("Payout")));
        if (tag.contains("Ledger", Tag.TAG_COMPOUND)) {
            var data = tag.getCompound("Ledger");
            try {
                ledger.restore(new PigmeeBankLedger.Snapshot(nonnegative(data.getString("Principal")),
                        data.contains("RateNumerator") ? nonnegative(data.getString("RateNumerator")) : BigInteger.valueOf(data.getLong("Rate")),
                        data.contains("RateDenominator") ? nonnegative(data.getString("RateDenominator")) : BigInteger.valueOf(1_000_000_000),
                        data.getLong("Time"), data.getLong("Scale")));
            } catch (IllegalArgumentException ignored) { ledger.clear(); }
        }
        // Also recover saves produced by the old detached writer (both formats present).
        if (ledger.isEmpty() && tag.contains("Deposits", Tag.TAG_LIST)) {
            legacyDeposits = tag.getList("Deposits", Tag.TAG_COMPOUND).copy();
        }
    }

    private void migrateLegacy() {
        if (legacyDeposits == null || level == null) return;
        var data = legacyDeposits;
        legacyDeposits = null;
        for (Tag raw : data) {
            CompoundTag entry = (CompoundTag) raw;
            int count = ledger.roomUpTo(entry.getInt("Count"));
            long start = entry.getLong("DepositedAt"), scale = entry.getLong("TimeScaleTicks");
            if (count > 0 && start >= 0 && scale >= 1 && scale <= Integer.MAX_VALUE) {
                long rate = PigmeeBankLedger.rateAt(PigmeeBankLedger.INITIAL_RATE, start, scale, now());
                ledger.addAtRate(PigmeeBankLedger.UNIT.multiply(BigInteger.valueOf(count)), rate,
                        now(), PigmeeCommonConfig.bankTimeScaleTicks());
            }
        }
        setChanged();
    }

    protected static BigInteger nonnegative(String value) {
        try { return new BigInteger(value).max(BigInteger.ZERO); }
        catch (NumberFormatException ignored) { return BigInteger.ZERO; }
    }

    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return saveWithoutMetadata(registries);
    }
    @Override public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
