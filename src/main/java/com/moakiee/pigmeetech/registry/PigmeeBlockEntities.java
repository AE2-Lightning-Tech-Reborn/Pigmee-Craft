package com.moakiee.pigmeetech.registry;


import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.pigmeetech.blockentity.PigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeetech.blockentity.PigmeeMolecularAssemblerBlockEntity;
import com.moakiee.pigmeetech.blockentity.PigmeePatternProviderBlockEntity;
import com.moakiee.pigmeetech.blockentity.PigmeeSynthesisStationBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(
                    Registries.BLOCK_ENTITY_TYPE, com.moakiee.pigmeetech.PigmeeTech.MODID);

    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<com.moakiee.pigmeetech.blockentity.PigmeeBankBlockEntity>> PIGMEE_BANK =
            BLOCK_ENTITY_TYPES.register("pigmee_bank", () -> BlockEntityType.Builder.of(
                    com.moakiee.pigmeetech.blockentity.PigmeeBankBlockEntity::new,
                    PigmeeBlocks.PIGMEE_BANK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<com.moakiee.pigmeetech.blockentity.PigmeeTankBlockEntity>> PIGMEE_TANK =
            BLOCK_ENTITY_TYPES.register("pigmee_tank", () -> BlockEntityType.Builder.of(
                    com.moakiee.pigmeetech.blockentity.PigmeeTankBlockEntity::new,
                    PigmeeBlocks.PIGMEE_TANK.get()).build(null));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<CrystalCatalyzerBlockEntity>>
            PIGMEE_CRYSTAL_CATALYZER =
                    BLOCK_ENTITY_TYPES.register(
                            "pigmee_crystal_catalyzer",
                            () ->
                                    BlockEntityType.Builder.<CrystalCatalyzerBlockEntity>of(
                                                    com.moakiee.pigmeetech.blockentity
                                                                    .PigmeeCrystalCatalyzerBlockEntity
                                                            ::new,
                                                    PigmeeBlocks.PIGMEE_CRYSTAL_CATALYZER.get())
                                            .build(null));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<PigmeeMentalmathUnitBlockEntity>>
            PIGMEE_MENTALMATH_UNIT =
                    BLOCK_ENTITY_TYPES.register(
                            "pigmee_mentalmath_unit",
                            () ->
                                    BlockEntityType.Builder.of(
                                                    PigmeeMentalmathUnitBlockEntity::new,
                                                    PigmeeBlocks.PIGMEE_MENTALMATH_UNIT.get())
                                            .build(null));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<PigmeePatternProviderBlockEntity>>
            PIGMEE_PATTERN_PROVIDER =
                    BLOCK_ENTITY_TYPES.register(
                            "pigmee_pattern_provider",
                            () ->
                                    BlockEntityType.Builder.of(
                                                    PigmeePatternProviderBlockEntity::new,
                                                    PigmeeBlocks.PIGMEE_PATTERN_PROVIDER.get())
                                            .build(null));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<PigmeeMolecularAssemblerBlockEntity>>
            PIGMEE_MOLECULAR_ASSEMBLER =
                    BLOCK_ENTITY_TYPES.register(
                            "pigmee_molecular_assembler",
                            () ->
                                    BlockEntityType.Builder.of(
                                                    PigmeeMolecularAssemblerBlockEntity::new,
                                                    PigmeeBlocks.PIGMEE_MOLECULAR_ASSEMBLER.get())
                                            .build(null));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<PigmeeSynthesisStationBlockEntity>>
            PIGMEE_SYNTHESIS_STATION =
                    BLOCK_ENTITY_TYPES.register(
                            "pigmee_synthesis_station",
                            () ->
                                    BlockEntityType.Builder.of(
                                                    PigmeeSynthesisStationBlockEntity::new,
                                                    PigmeeBlocks.PIGMEE_SYNTHESIS_STATION.get())
                                            .build(null));
}
