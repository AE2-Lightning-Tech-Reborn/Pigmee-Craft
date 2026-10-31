package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.PigmeeCraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeSounds {
    public static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(Registries.SOUND_EVENT, PigmeeCraft.MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> HAKIMI_HISS =
            SOUNDS.register("hakimi_hiss", () -> SoundEvent.createVariableRangeEvent(PigmeeCraft.id("hakimi_hiss")));

    private PigmeeSounds() {
    }
}
