package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.registry.*;

import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;

import com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeePatternProviderBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity;

import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class Ae2BlockEntities {
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AEBaseBlockEntity>> PIGMEE_CRYSTAL_CATALYZER =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                    ? PigmeeBlockEntities.BLOCK_ENTITY_TYPES.register("pigmee_crystal_catalyzer", () ->
                            BlockEntityType.Builder.<AEBaseBlockEntity>of(LightningTechIntegration::createCatalyzerEntity,
                                    Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER.get()).build(null)) : null;

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AENetworkedBlockEntity>> PIGMEE_MENTALMATH_UNIT =
            PigmeeBlockEntities.BLOCK_ENTITY_TYPES.register("pigmee_mentalmath_unit", () ->
                    BlockEntityType.Builder.<AENetworkedBlockEntity>of((pos, state) ->
                            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                                    ? LightningTechIntegration.createMentalmathEntity(pos, state)
                                    : new appeng.blockentity.crafting.CraftingBlockEntity(
                                            Ae2BlockEntities.PIGMEE_MENTALMATH_UNIT.get(), pos, state),
                            Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AENetworkedBlockEntity>> BIG_PIGMEE_MENTALMATH_UNIT =
            Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT == null ? null :
                    PigmeeBlockEntities.BLOCK_ENTITY_TYPES.register("big_pigmee_mentalmath_unit", () ->
                            BlockEntityType.Builder.<AENetworkedBlockEntity>of(LightningTechIntegration::createBigMentalmathEntity,
                                    Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get()).build(null));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<PigmeePatternProviderBlockEntity>>
            PIGMEE_PATTERN_PROVIDER =
                    PigmeeBlockEntities.BLOCK_ENTITY_TYPES.register(
                            "pigmee_pattern_provider",
                            () ->
                                    BlockEntityType.Builder.of(
                                                    PigmeePatternProviderBlockEntity::new,
                                                    Ae2Blocks.PIGMEE_PATTERN_PROVIDER.get())
                                            .build(null));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<PigmeeMolecularAssemblerBlockEntity>>
            PIGMEE_MOLECULAR_ASSEMBLER =
                    PigmeeBlockEntities.BLOCK_ENTITY_TYPES.register(
                            "pigmee_molecular_assembler",
                            () ->
                                    BlockEntityType.Builder.of(
                                                    PigmeeMolecularAssemblerBlockEntity::new,
                                                    Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get())
                                            .build(null));

    public static final DeferredHolder<
                    BlockEntityType<?>, BlockEntityType<PigmeeSynthesisStationBlockEntity>>
            PIGMEE_SYNTHESIS_STATION =
                    PigmeeBlockEntities.BLOCK_ENTITY_TYPES.register(
                            "pigmee_synthesis_station",
                            () ->
                                    BlockEntityType.Builder.of(
                                                    PigmeeSynthesisStationBlockEntity::new,
                                                    Ae2Blocks.PIGMEE_SYNTHESIS_STATION.get())
                                            .build(null));
}
