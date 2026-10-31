package com.moakiee.pigmeecraft.registry;


import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.grid.AENetworkedBlockEntity;
import com.moakiee.pigmeecraft.integration.lt.LightningTechIntegration;

import com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeePatternProviderBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeBlockEntities {
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_TYPES =
            DeferredRegister.create(
                    Registries.BLOCK_ENTITY_TYPE, com.moakiee.pigmeecraft.PigmeeCraft.MODID);

    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity>> PIGMEE_BANK =
            BLOCK_ENTITY_TYPES.register("pigmee_bank", () -> BlockEntityType.Builder.of(
                    com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity::new,
                    PigmeeBlocks.PIGMEE_BANK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity>> PIGMEE_TANK =
            BLOCK_ENTITY_TYPES.register("pigmee_tank", () -> BlockEntityType.Builder.of(
                    com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity::new,
                    PigmeeBlocks.PIGMEE_TANK.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.moakiee.pigmeecraft.blockentity.FumoBlockEntity>> FUMO =
            BLOCK_ENTITY_TYPES.register("fumo", () -> {
                var blocks = new java.util.ArrayList<net.minecraft.world.level.block.Block>();
                blocks.add(PigmeeFumos.PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.RAINBOW_PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.CREATIVE_PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.FLYING_PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.WINGED_PIGMEE_FUMO.get());
                if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech())
                    blocks.add(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get());
                return BlockEntityType.Builder.of(com.moakiee.pigmeecraft.blockentity.FumoBlockEntity::new,
                        blocks.toArray(net.minecraft.world.level.block.Block[]::new)).build(null);
            });

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AEBaseBlockEntity>> PIGMEE_CRYSTAL_CATALYZER =
            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                    ? BLOCK_ENTITY_TYPES.register("pigmee_crystal_catalyzer", () ->
                            BlockEntityType.Builder.<AEBaseBlockEntity>of(LightningTechIntegration::createCatalyzerEntity,
                                    PigmeeBlocks.PIGMEE_CRYSTAL_CATALYZER.get()).build(null)) : null;

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AENetworkedBlockEntity>> PIGMEE_MENTALMATH_UNIT =
            BLOCK_ENTITY_TYPES.register("pigmee_mentalmath_unit", () ->
                    BlockEntityType.Builder.<AENetworkedBlockEntity>of((pos, state) ->
                            com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()
                                    ? LightningTechIntegration.createMentalmathEntity(pos, state)
                                    : new appeng.blockentity.crafting.CraftingBlockEntity(
                                            PigmeeBlockEntities.PIGMEE_MENTALMATH_UNIT.get(), pos, state),
                            PigmeeBlocks.PIGMEE_MENTALMATH_UNIT.get()).build(null));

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
