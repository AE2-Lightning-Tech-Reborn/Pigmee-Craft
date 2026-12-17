package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import appeng.block.AEBaseEntityBlock;
import appeng.blockentity.AEBaseBlockEntity;
import appeng.blockentity.grid.AENetworkBlockEntity;
import com.moakiee.ae2lt.api.cell.MysteriousCellRewards;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.ae2lt.util.NaturalLightningOrigin;
import com.moakiee.pigmeecraft.block.PigmeeCrystalCatalyzerBlock;
import com.moakiee.pigmeecraft.block.PigmeeMentalmathUnitBlock;
import com.moakiee.pigmeecraft.blockentity.PigmeeCrystalCatalyzerBlockEntity;
import com.moakiee.pigmeecraft.blockentity.BigPigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeecraft.blockentity.PigmeeMentalmathUnitBlockEntity;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.event.PigmeeLightningEvents;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.MinecraftForge;

/** Do not load this class unless Lightning Tech is installed. */
public final class LightningTechIntegration {
    private LightningTechIntegration() {}

    public static Block createCatalyzerBlock() {
        return new PigmeeCrystalCatalyzerBlock();
    }

    public static CrystalCatalyzerBlockEntity createCatalyzerEntity(BlockPos pos, BlockState state) {
        return new PigmeeCrystalCatalyzerBlockEntity(pos, state);
    }

    public static AEBaseEntityBlock<?> createMentalmathBlock() { return new PigmeeMentalmathUnitBlock(); }
    public static AENetworkBlockEntity createMentalmathEntity(BlockPos pos, BlockState state) {
        return new PigmeeMentalmathUnitBlockEntity(pos, state);
    }
    public static AENetworkBlockEntity createBigMentalmathEntity(BlockPos pos, BlockState state) {
        return new BigPigmeeMentalmathUnitBlockEntity(pos, state);
    }
    public static boolean isNaturalLightning(LightningBolt bolt) {
        // Custom bolts can skip LightningBolt.defineSynchedData and lack AE2LT's origin flag.
        return bolt instanceof NaturalLightningOrigin origin && bolt.getClass() == LightningBolt.class
                && origin.ae2lt$isNaturalWeatherLightning();
    }
    public static void registerEvents() {
        MinecraftForge.EVENT_BUS.register(PigmeeLightningEvents.class);
    }
    @SuppressWarnings("unchecked")
    public static void setup() {
        MysteriousCellRewards.registerRareReward(new MysteriousCellRewards.Reward(
                "research_note", PigmeeCommonConfig::easterEggWeight,
                () -> new ItemStack(PigmeeItems.RESEARCH_NOTE.get())));
        var catalyst = (PigmeeCrystalCatalyzerBlock) Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER.get();
        var catalystType = Ae2BlockEntities.PIGMEE_CRYSTAL_CATALYZER.get();
        catalyst.setBlockEntity(CrystalCatalyzerBlockEntity.class, catalystType, null,
                CrystalCatalyzerBlockEntity::serverTick);
        AEBaseBlockEntity.registerBlockEntityItem(catalystType, catalyst.asItem());

        var mental = (PigmeeMentalmathUnitBlock) Ae2Blocks.PIGMEE_MENTALMATH_UNIT.get();
        var mentalType = (BlockEntityType<PigmeeMentalmathUnitBlockEntity>) (BlockEntityType<?>) Ae2BlockEntities.PIGMEE_MENTALMATH_UNIT.get();
        mental.setBlockEntity(PigmeeMentalmathUnitBlockEntity.class, mentalType, null, null);
        AEBaseBlockEntity.registerBlockEntityItem(mentalType, mental.asItem());
        if (Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT != null) {
            var big = (PigmeeMentalmathUnitBlock) Ae2Blocks.BIG_PIGMEE_MENTALMATH_UNIT.get();
            var type = (BlockEntityType<PigmeeMentalmathUnitBlockEntity>) (BlockEntityType<?>) Ae2BlockEntities.BIG_PIGMEE_MENTALMATH_UNIT.get();
            big.setBlockEntity(PigmeeMentalmathUnitBlockEntity.class, type, null, (level, pos, state, unit) ->
                    ((BigPigmeeMentalmathUnitBlockEntity) unit).serverTick());
            AEBaseBlockEntity.registerBlockEntityItem(type, big.asItem());
        }
    }
}
