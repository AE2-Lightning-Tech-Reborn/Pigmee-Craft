package com.moakiee.pigmeecraft.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import net.minecraft.network.chat.Component;

/** A storage bus can send a whole long batch. Neither the balance nor the reward is ME stock. */
record MentalmathBankStorage(PigmeeBankBlockEntity bank) implements MEStorage {
    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (!AEItemKey.of(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.asItem()).equals(what)) return 0;
        return bank.insertMentalmath(amount, mode == Actionable.SIMULATE);
    }

    @Override
    public Component getDescription() { return bank.getDisplayName(); }
}
