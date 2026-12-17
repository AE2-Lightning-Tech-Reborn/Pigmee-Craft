package com.moakiee.pigmeecraft.blockentity;

import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.logic.bank.PigmeeBankLedger;
import com.moakiee.pigmeecraft.util.PigmeeValueIo;
import java.math.BigInteger;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.TypedEntityData;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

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
        if (level == null || level.isClientSide() || !canDiscardDust()) return false;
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
        if (level != null && !level.isClientSide()) {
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
        stack.set(DataComponents.BLOCK_ENTITY_DATA, TypedEntityData.of(getType(), data));
        return stack;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        saveAccountTag(PigmeeValueIo.writableTag(output),
                level != null ? level.registryAccess() : net.minecraft.core.RegistryAccess.EMPTY);
    }

    protected void saveAccountTag(CompoundTag tag, HolderLookup.Provider registries) {
        migrateLegacy();
        tag.putString("Payout", settled.toString());
        if (legacyDeposits != null) {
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
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        loadAccountTag(PigmeeValueIo.readableTag(input), input.lookup());
    }

    protected void loadAccountTag(CompoundTag tag, HolderLookup.Provider registries) {
        ledger.clear();
        legacyDeposits = null;
        settled = tag.getString("Payout").map(PigmeeAccountBlockEntity::nonnegative)
                .orElseGet(() -> BigInteger.valueOf(Math.max(0, tag.getIntOr("Payout", 0))));
        tag.getCompound("Ledger").ifPresent(data -> {
            try {
                ledger.restore(new PigmeeBankLedger.Snapshot(
                        nonnegative(data.getStringOr("Principal", "0")),
                        data.contains("RateNumerator") ? nonnegative(data.getStringOr("RateNumerator", "0"))
                                : BigInteger.valueOf(data.getLongOr("Rate", 0L)),
                        data.contains("RateDenominator") ? nonnegative(data.getStringOr("RateDenominator", "0"))
                                : BigInteger.valueOf(1_000_000_000),
                        data.getLongOr("Time", 0L), data.getLongOr("Scale", 1L)));
            } catch (IllegalArgumentException ignored) { ledger.clear(); }
        });
        if (ledger.isEmpty()) {
            tag.getList("Deposits").ifPresent(list -> legacyDeposits = list.copy());
        }
    }

    private void migrateLegacy() {
        if (legacyDeposits == null || level == null) return;
        var data = legacyDeposits;
        legacyDeposits = null;
        for (Tag raw : data) {
            if (!(raw instanceof CompoundTag entry)) continue;
            int count = ledger.roomUpTo(entry.getIntOr("Count", 0));
            long start = entry.getLongOr("DepositedAt", -1L), scale = entry.getLongOr("TimeScaleTicks", 0L);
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
