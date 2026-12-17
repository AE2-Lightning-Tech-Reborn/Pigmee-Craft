package com.moakiee.pigmeecraft.registry;

import com.moakiee.pigmeecraft.util.PigmeeValueIo;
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
            BLOCK_ENTITY_TYPES.register("pigmee_bank", () -> PigmeeValueIo.blockEntityType(
                    com.moakiee.pigmeecraft.blockentity.PigmeeBankBlockEntity::new,
                    PigmeeBlocks.PIGMEE_BANK.get()));

    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity>> PIGMEE_TANK =
            BLOCK_ENTITY_TYPES.register("pigmee_tank", () -> PigmeeValueIo.blockEntityType(
                    com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity::new,
                    PigmeeBlocks.PIGMEE_TANK.get()));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<com.moakiee.pigmeecraft.blockentity.FumoBlockEntity>> FUMO =
            BLOCK_ENTITY_TYPES.register("fumo", () -> {
                var blocks = new java.util.ArrayList<net.minecraft.world.level.block.Block>();
                blocks.add(PigmeeFumos.PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.HAKIMI_FUMO.get());
                blocks.add(PigmeeFumos.RAINBOW_PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.CREATIVE_PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.FLYING_PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.WINGED_PIGMEE_FUMO.get());
                blocks.add(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get());
                com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.addBlocks(blocks);
                return PigmeeValueIo.blockEntityType(com.moakiee.pigmeecraft.blockentity.FumoBlockEntity::new,
                        blocks.toArray(net.minecraft.world.level.block.Block[]::new));
            });

    public static final DeferredHolder<BlockEntityType<?>,
            BlockEntityType<com.moakiee.pigmeecraft.blockentity.PigmeeDimensionBlockEntity>> PIGMEE_DIMENSION =
            BLOCK_ENTITY_TYPES.register("pigmee_dimension", () -> PigmeeValueIo.blockEntityType(
                    com.moakiee.pigmeecraft.blockentity.PigmeeDimensionBlockEntity::new,
                    PigmeeBlocks.PIGMEE_ODD_DIMENSION.get(),
                    PigmeeBlocks.PIGMEE_EVEN_DIMENSION.get(),
                    PigmeeBlocks.PIGMEE_CUSTOM_DIMENSION.get()));
}
