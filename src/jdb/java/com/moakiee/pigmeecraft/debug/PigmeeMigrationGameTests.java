package com.moakiee.pigmeecraft.debug;

import appeng.core.definitions.AEBlocks;
import appeng.core.definitions.AEItems;
import com.google.gson.JsonParser;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.ae2lt.item.FixedInfiniteCellItem;
import com.moakiee.ae2lt.machine.crystalcatalyzer.CrystalCatalyzerInventory;
import com.moakiee.ae2lt.registry.ModFumos;
import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.PigmeeCrystalCatalyzerBlockEntity;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import com.moakiee.pigmeecraft.migration.LegacyPigmeeIds;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluids;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PigmeeCraft.MODID)
@PrefixGameTestTemplate(false)
public final class PigmeeMigrationGameTests {
    @GameTest(template = "pigmee_station_empty", timeoutTicks = 140)
    public static void catalyzerProcessesOnDistinctTicks(GameTestHelper helper) {
        var pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER.get());
        var host = (CrystalCatalyzerBlockEntity) helper.getBlockEntity(pos);
        var inventory = host.getInventory();
        inventory.setItemDirect(CrystalCatalyzerInventory.SLOT_CATALYST, AEBlocks.QUARTZ_BLOCK.stack(64));
        host.getTank().setFluid(new FluidStack(Fluids.WATER, 1000));
        helper.onEachTick(() -> {
            int progress = host.getProcessingTicksSpent();
            if (progress > 0 && progress < 99) {
                for (int i = 0; i < 10; i++) {
                    CrystalCatalyzerBlockEntity.serverTick(helper.getLevel(), host.getBlockPos(), host.getBlockState(), host);
                }
                helper.assertTrue(host.getProcessingTicksSpent() <= progress + 1,
                        "Repeated calls must advance at most one tick");
            }
        });
        helper.runAfterDelay(80, () -> helper.assertTrue(
                inventory.getStackInSlot(CrystalCatalyzerInventory.SLOT_OUTPUT).isEmpty(), "Cycle completed too early"));
        helper.succeedWhen(() -> {
            var output = inventory.getStackInSlot(CrystalCatalyzerInventory.SLOT_OUTPUT);
            helper.assertTrue(output.is(AEItems.CERTUS_QUARTZ_CRYSTAL.asItem()) && output.getCount() == 1,
                    "A water cycle must produce the recipe's base yield");
            helper.assertTrue(host.getFluid().isEmpty() && host.getMainNode().getNode() == null
                    && inventory.getStackInSlot(CrystalCatalyzerInventory.SLOT_CATALYST).getCount() == 64,
                    "Cycle must use one bucket, retain catalysts, and stay off-grid");
        });
    }

    @GameTest(template = "pigmee_station_empty")
    public static void splitCatalyzerAndLegacyRewardResolve(GameTestHelper helper) {
        var pos = new BlockPos(1, 1, 1);
        var block = Ae2Blocks.PIGMEE_CRYSTAL_CATALYZER.get();
        helper.setBlock(pos, block);
        helper.assertTrue(helper.getBlockEntity(pos) instanceof PigmeeCrystalCatalyzerBlockEntity,
                "Pigmee Craft owns the catalyzer block entity");
        var host = (PigmeeCrystalCatalyzerBlockEntity) helper.getBlockEntity(pos);
        var id = PigmeeCraft.id("pigmee_crystal_catalyzer");
        helper.assertTrue(host.saveWithId().getString("id").equals(id.toString()) && block.asItem() != net.minecraft.world.item.Items.AIR,
                "Catalyzer must save its new id and drop its own item");
        helper.assertTrue(LegacyPigmeeIds.registryId(new ResourceLocation("ae2lt", id.getPath())).equals(id),
                "Legacy catalyzer mapping is missing");
        helper.assertTrue(host.getCapability(ForgeCapabilities.FLUID_HANDLER).isPresent()
                && !host.getCapability(ForgeCapabilities.ENERGY).isPresent()
                && host.getUpgrades().size() == 0 && host.getMinimumProcessTicks() == 100,
                "Standalone catalyzer capabilities or processing policy changed");

        var rare = FixedInfiniteCellItem.CellOutcome.fromTypeId((byte) 4);
        helper.assertTrue(FixedInfiniteCellItem.createDisplayedResultStack(rare).is(PigmeeItems.RESEARCH_NOTE.get()),
                "Legacy rare cell should yield a Pigmee Craft research note");

        var doll = new net.minecraft.nbt.CompoundTag();
        doll.putString("id", "ae2lt:fumo");
        var pigmee = BlockEntity.loadStatic(helper.absolutePos(pos), PigmeeFumos.PIGMEE_FUMO.get().defaultBlockState(), doll);
        var author = BlockEntity.loadStatic(helper.absolutePos(pos), ModFumos.MOAKIEE_FUMO.get().defaultBlockState(), doll);
        helper.assertTrue(pigmee instanceof com.moakiee.pigmeecraft.blockentity.FumoBlockEntity
                && author instanceof com.moakiee.ae2lt.blockentity.FumoBlockEntity,
                "Legacy doll data must use the block's owner");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void legacyRegistryAdvancementAndRecipeIdsResolve(GameTestHelper helper) {
        var level = helper.getLevel();
        var legacyItemId = new ResourceLocation("ae2lt", "pigmee_fumo");
        var migratedItemId = LegacyPigmeeIds.registryId(legacyItemId);
        helper.assertTrue(migratedItemId.equals(PigmeeCraft.id("pigmee_fumo")),
                "legacy registry id maps to Pigmee Craft");

        var legacyAdvancementId = new ResourceLocation("ae2lt", "main/pig_zip");
        var migratedAdvancementId = LegacyPigmeeIds.advancementId(legacyAdvancementId);
        helper.assertTrue(level.getServer().getAdvancements().getAdvancement(migratedAdvancementId) != null,
                "legacy advancement id resolves to the current advancement");

        var currentRecipe = level.getRecipeManager().byKey(PigmeeCraft.id("pigmee_fumo"));
        var legacyRecipe = level.getRecipeManager().byKey(new ResourceLocation("ae2lt", "pigmee_fumo"));
        helper.assertTrue(currentRecipe.isPresent() && legacyRecipe.equals(currentRecipe),
                "legacy recipe id resolves to the current recipe");

        var unrelatedId = new ResourceLocation("ae2lt", "pigmee_running_wheel");
        helper.assertTrue(LegacyPigmeeIds.registryId(unrelatedId).equals(unrelatedId),
                "unlisted registry ids remain unchanged");
        helper.succeed();
    }

    @GameTest(template = "pigmee_station_empty")
    public static void oldAdvancementSaveLoadsAndWritesNewNamespace(GameTestHelper helper) throws Exception {
        var file = Files.createTempFile("pigmee-advancement-", ".json");
        try {
            int version = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            Files.writeString(file, """
                    {
                      "ae2lt:main/pig_zip":{"criteria":{"get_pigmee_core":"2026-10-31 00:00:00 +0000"},"done":true},
                      "minecraft:recipes/building_blocks/stone_stairs":{"criteria":{"has_stone":"2026-12-11 03:45:28 +0800"},"done":true},
                      "minecraft:recipes/building_blocks/cobblestone_stairs":{"criteria":{"has_cobblestone":"2026-12-11 03:45:29 +0800"},"done":true},
                      "DataVersion":%d
                    }
                    """.formatted(version));
            var server = helper.getLevel().getServer();
            var player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "PigmeeMigration"));
            var progress = new PlayerAdvancements(DataFixers.getDataFixer(), server.getPlayerList(), server.getAdvancements(), file, player);
            var advancement = server.getAdvancements().getAdvancement(PigmeeCraft.id("main/pig_zip"));
            helper.assertTrue(advancement != null && progress.getOrStartProgress(advancement).isDone(),
                    "old advancement progress lost");
            progress.save();
            var saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            helper.assertTrue(saved.has("pigmeecraft:main/pig_zip") && !saved.has("ae2lt:main/pig_zip"),
                    "progress still uses old ID");
            helper.assertTrue(saved.get("DataVersion").getAsInt() == version, "unexpected data version");
            for (String material : List.of("stone", "cobblestone")) {
                String key = "minecraft:recipes/building_blocks/" + material + "_stairs";
                helper.assertTrue(saved.has(key) && saved.getAsJsonObject(key).getAsJsonObject("criteria").has("has_" + material),
                        "lost recipe progress for " + key);
            }
            progress.stopListening();
        } finally {
            Files.deleteIfExists(file);
        }
        helper.succeed();
    }
}
