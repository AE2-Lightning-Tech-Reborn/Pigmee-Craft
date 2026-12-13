package com.moakiee.pigmeecraft.debug;

import com.google.gson.JsonParser;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Items;
import com.moakiee.pigmeecraft.integration.ae2.Ae2Blocks;
import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import com.moakiee.ae2lt.api.cell.MysteriousCellRewards;
import com.moakiee.ae2lt.item.FixedInfiniteCellItem;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.migration.LegacyPigmeeIds;
import com.moakiee.pigmeecraft.blockentity.PigmeeMolecularAssemblerBlockEntity;
import com.moakiee.pigmeecraft.logic.research.*;
import com.moakiee.pigmeecraft.registry.*;
import com.mojang.authlib.GameProfile;
import java.nio.file.Files;
import java.util.*;
import net.minecraft.SharedConstants;
import net.minecraft.core.*;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.*;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.PlayerAdvancements;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.*;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeMigrationGameTests {
    private static final BlockPos POS = new BlockPos(2, 2, 2);

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void everyMovedItemKeepsCountComponentsAndWritesNewId(GameTestHelper h) {
        for (var entry : PigmeeItems.ITEMS.getEntries()) {
            if (!LegacyPigmeeIds.registryId(ResourceLocation.fromNamespaceAndPath("ae2lt",
                    entry.getId().getPath())).equals(entry.getId())) continue;
            var stack = new ItemStack(entry.get(), 1);
            stack.set(DataComponents.CUSTOM_NAME, Component.literal("legacy named item"));
            var old = legacy(stack.save(h.getLevel().registryAccess()));
            var loaded = ItemStack.parse(h.getLevel().registryAccess(), old).orElseThrow();
            h.assertTrue(ItemStack.matches(stack, loaded), "item/components lost: " + entry.getId());
            h.assertTrue(((CompoundTag) loaded.save(h.getLevel().registryAccess())).getString("id")
                    .equals(entry.getId().toString()), "did not write new item ID");
        }
        h.assertTrue(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2lt:pigmee_fumo"))
                == PigmeeFumos.PIGMEE_FUMO_ITEM.get(), "ordinary pigmee must migrate to Pigmee Craft");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void nestedContainerItemsMigrate(GameTestHelper h) {
        var box = new ItemStack(Items.SHULKER_BOX);
        box.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(List.of(
                new ItemStack(Ae2Items.PIGMEE_STORAGE_COMPONENT.get(), 37),
                Ae2Blocks.PIGMEE_PATTERN_PROVIDER.toStack())));
        var loaded = ItemStack.parse(h.getLevel().registryAccess(), legacy(box.save(h.getLevel().registryAccess()))).orElseThrow();
        h.assertTrue(ItemStack.matches(box, loaded), "nested inventory was not preserved");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void blockPalettesAndEveryMachineTypeMigrate(GameTestHelper h) {
        for (var entry : PigmeeBlocks.BLOCKS.getEntries()) {
            if (!LegacyPigmeeIds.registryId(ResourceLocation.fromNamespaceAndPath("ae2lt",
                    entry.getId().getPath())).equals(entry.getId())) continue;
            for (var state : entry.get().getStateDefinition().getPossibleStates()) {
                var tag = (CompoundTag) legacy(NbtUtils.writeBlockState(state));
                var loaded = NbtUtils.readBlockState(h.getLevel().holderLookup(net.minecraft.core.registries.Registries.BLOCK), tag);
                h.assertTrue(loaded.equals(state), "block state lost: " + tag);
            }
            var state = entry.get().defaultBlockState();
            h.setBlock(POS, state);
            var be = h.getLevel().getBlockEntity(h.absolutePos(POS));
            if (be != null) {
                be.getPersistentData().putInt("MigrationSentinel", 91);
                var old = (CompoundTag) legacy(be.saveWithFullMetadata(h.getLevel().registryAccess()));
                var loaded = BlockEntity.loadStatic(be.getBlockPos(), state, old, h.getLevel().registryAccess());
                h.assertTrue(loaded != null && loaded.getType() == be.getType(), "block entity type lost: " + entry.getId());
                h.assertTrue(loaded.getPersistentData().getInt("MigrationSentinel") == 91, "block entity data lost");
            }
        }
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void machineInventoryRetainsOldNestedItems(GameTestHelper h) {
        h.setBlock(POS, Ae2Blocks.PIGMEE_MOLECULAR_ASSEMBLER.get());
        PigmeeMolecularAssemblerBlockEntity be = h.getBlockEntity(POS);
        var input = new ItemStack(Ae2Items.PIGMEE_STORAGE_COMPONENT.get(), 23);
        be.getInternalInventory().setItemDirect(0, input);
        var tag = (CompoundTag) legacy(be.saveWithFullMetadata(h.getLevel().registryAccess()));
        var loaded = (PigmeeMolecularAssemblerBlockEntity) BlockEntity.loadStatic(be.getBlockPos(), be.getBlockState(), tag, h.getLevel().registryAccess());
        h.assertTrue(loaded != null && ItemStack.matches(input, loaded.getInternalInventory().getStackInSlot(0)), "assembler inventory lost");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void filledStorageCellRetainsAeKeys(GameTestHelper h) {
        var stack = Ae2Items.PIGMEE_STORAGE_CELL.toStack();
        var storage = StorageCells.getCellInventory(stack, null);
        h.assertTrue(storage != null, "cell storage missing");
        var key = AEItemKey.of(Ae2Items.PIGMEE_STORAGE_COMPONENT.get());
        h.assertTrue(storage.insert(key, 67, Actionable.MODULATE, IActionSource.empty()) == 67, "fixture insertion failed");
        var loaded = ItemStack.parse(h.getLevel().registryAccess(), legacy(stack.save(h.getLevel().registryAccess()))).orElseThrow();
        var restored = StorageCells.getCellInventory(loaded, null);
        h.assertTrue(restored != null && restored.extract(key, 100, Actionable.SIMULATE, IActionSource.empty()) == 67, "cell contents lost");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void oldResearchNoteKeepsSeedOrderAndConsumedFlag(GameTestHelper h) {
        var seed = UUID.randomUUID();
        var ids = new ArrayList<ResourceLocation>(Collections.nCopies(9, ResourceLocation.parse("ae2lt:pigmee_core")));
        ids.set(1, ResourceLocation.parse("ae2lt:module_undying"));
        var note = PigmeeItems.RESEARCH_NOTE.toStack();
        new ResearchNoteData(seed, RitualGoal.HYPERDIMENSIONAL_PIGMEE, ids,
                Collections.nCopies(9, "item.ae2lt.pigmee_core"), true).writeTo(note);
        var loaded = ItemStack.parse(h.getLevel().registryAccess(), legacy(note.save(h.getLevel().registryAccess()))).orElseThrow();
        var data = ResearchNoteData.read(loaded);
        h.assertTrue(data != null && data.ritualSeed().equals(seed) && data.consumed(), "note metadata lost");
        h.assertTrue(data.recipeItems().get(0).equals(PigmeeCraft.id("pigmee_core"))
                && data.recipeItems().get(1).equals(ResourceLocation.parse("ae2lt:module_overload_protection")), "raw note recipe IDs not migrated");
        h.assertTrue(data.descriptionKeys().get(0).equals("item.pigmeecraft.pigmee_core"), "old note translation missing");
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void oldAdvancementSaveLoadsAndWritesNewNamespace(GameTestHelper h) throws Exception {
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
            var server = h.getLevel().getServer();
            var player = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "PigmeeMigration"));
            var progress = new PlayerAdvancements(DataFixers.getDataFixer(), server.getPlayerList(), server.getAdvancements(), file, player);
            var advancement = server.getAdvancements().get(PigmeeCraft.id("main/pig_zip"));
            h.assertTrue(advancement != null && progress.getOrStartProgress(advancement).isDone(), "old advancement progress lost");
            progress.save();
            var saved = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            h.assertTrue(saved.has("pigmeecraft:main/pig_zip") && !saved.has("ae2lt:main/pig_zip"), "progress still uses old ID");
            h.assertTrue(saved.get("DataVersion").getAsInt() == version, "unexpected data version");
            for (String material : List.of("stone", "cobblestone")) {
                String key = "minecraft:recipes/building_blocks/" + material + "_stairs";
                h.assertTrue(saved.has(key) && saved.getAsJsonObject(key).getAsJsonObject("criteria").has("has_" + material),
                        "lost recipe progress for " + key);
            }
            progress.stopListening();
        } finally { Files.deleteIfExists(file); }
        h.succeed();
    }

    @GameTest(templateNamespace="pigmeecraft", template="pigmee_station_empty")
    public static void legacyRecipeLookupAndOptionalRewardWork(GameTestHelper h) {
        var manager = h.getLevel().getRecipeManager();
        var current = manager.byKey(PigmeeCraft.id("pigmee_pattern_provider"));
        h.assertTrue(current.isPresent() && manager.byKey(ResourceLocation.parse("ae2lt:pigmee_pattern_provider")).equals(current), "old encoded recipe ID lost");
        h.assertTrue(MysteriousCellRewards.hasRareReward(), "addon reward not registered");
        h.assertTrue(FixedInfiniteCellItem.createDisplayedResultStack(FixedInfiniteCellItem.CellOutcome.ADDON_REWARD).is(PigmeeItems.RESEARCH_NOTE.get()), "reward is not a research note");
        h.succeed();
    }

    /** Reconstruct the old on-disk namespace, including nested components/AE keys. */
    private static Tag legacy(Tag tag) {
        if (tag instanceof StringTag text) return StringTag.valueOf(text.getAsString().replace("pigmeecraft:", "ae2lt:"));
        if (tag instanceof CompoundTag compound) {
            var copy = new CompoundTag();
            for (var key : compound.getAllKeys()) copy.put(key, legacy(compound.get(key)));
            return copy;
        }
        if (tag instanceof ListTag list) {
            var copy = new ListTag();
            for (var child : list) copy.add(legacy(child));
            return copy;
        }
        return tag.copy();
    }
}
