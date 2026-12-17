package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.entity.RitualHyperdimensionalPigmeeEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeEntities {
    public static final DeferredRegister<EntityType<?>> ENTITY_TYPES =
            DeferredRegister.create(Registries.ENTITY_TYPE, PigmeeCraft.MODID);

    public static final DeferredHolder<
                    EntityType<?>, EntityType<RitualHyperdimensionalPigmeeEntity>>
            RITUAL_HYPERDIMENSIONAL_PIGMEE =
                    com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech() ? ENTITY_TYPES.register(
                            "ritual_hyperdimensional_pigmee",
                            () ->
                                    EntityType.Builder.<RitualHyperdimensionalPigmeeEntity>of(
                                                    RitualHyperdimensionalPigmeeEntity::new,
                                                    MobCategory.MISC)
                                            .sized(0.25F, 0.25F)
                                            .clientTrackingRange(10)
                                            .updateInterval(10)
                                            .build(ResourceKey.create(Registries.ENTITY_TYPE,
                                                    PigmeeCraft.id("ritual_hyperdimensional_pigmee")))) : null;
}
