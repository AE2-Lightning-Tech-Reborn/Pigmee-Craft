package com.moakiee.pigmeecraft.integration.ae2;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.stacks.AEKey;
import appeng.api.storage.MEStorage;
import com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;

/** A storage bus can send a whole long batch. Neither the balance nor the reward is ME stock. */
record MentalmathBankStorage(PigmeeBankBlockEntity bank) implements MEStorage {
    static void attach(AttachCapabilitiesEvent<BlockEntity> event) {
        if (!PigmeeCompat.hasExactCpu() || !(event.getObject() instanceof PigmeeBankBlockEntity bank)) return;
        LazyOptional<MEStorage> storage = LazyOptional.of(() -> new MentalmathBankStorage(bank));
        event.addCapability(com.moakiee.pigmeecraft.PigmeeCraft.id(
                "mentalmath_bank_storage"), new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> capability, Direction side) {
                return capability == appeng.capabilities.Capabilities.STORAGE ? storage.cast() : LazyOptional.empty();
            }
        });
        event.addListener(storage::invalidate);
    }

    @Override
    public long insert(AEKey what, long amount, Actionable mode, IActionSource source) {
        if (!AEItemKey.of(Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get().asItem()).equals(what)) return 0;
        return bank.insertMentalmath(amount, mode == Actionable.SIMULATE);
    }

    @Override
    public Component getDescription() { return bank.getDisplayName(); }
}
