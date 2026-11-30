package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.effect.PigFriendshipEffect;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraftforge.registries.RegistryObject;
import net.minecraftforge.registries.DeferredRegister;

public final class PigmeeEffects {
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(Registries.MOB_EFFECT, PigmeeCraft.MODID);

    public static final RegistryObject< PigFriendshipEffect> PIG_FRIENDSHIP =
            EFFECTS.register("pig_friendship", PigFriendshipEffect::new);

    private PigmeeEffects() {
    }
}
