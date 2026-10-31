package com.moakiee.pigmeecraft.debug;

import appeng.api.config.Actionable;
import appeng.api.networking.security.IActionSource;
import appeng.api.stacks.AEItemKey;
import appeng.api.storage.StorageCells;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import java.nio.file.*;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Run on an isolated old-LT server, then twice with the split LT + addon. Never bundled. */
@EventBusSubscriber
public final class PigmeeWorldMigrationProbe {
    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        String mode = System.getProperty("pigmee.worldFixtureMode", "");
        if (mode.isEmpty()) return;
        var server = event.getServer();
        try {
            var level = server.overworld();
            var manifest = JsonParser.parseString(Files.readString(Path.of(System.getProperty("pigmee.migrationManifest"))))
                    .getAsJsonObject().getAsJsonArray("registry_paths");
            var items = new ArrayList<String>();
            var blocks = new ArrayList<String>();
            String ns = mode.equals("create") ? "ae2lt" : "pigmeecraft";
            for (var element : manifest) {
                String path = element.getAsString();
                var id = ResourceLocation.fromNamespaceAndPath(ns, path);
                if (BuiltInRegistries.ITEM.containsKey(id)) items.add(path);
                if (BuiltInRegistries.BLOCK.containsKey(id)) blocks.add(path);
            }
            Collections.sort(items);
            Collections.sort(blocks);
            if (mode.equals("create")) {
                for (int i = 0; i < items.size(); i++) {
                    var chestPos = new BlockPos(i / 27 * 2, 80, 0);
                    level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
                    var chest = (ChestBlockEntity) level.getBlockEntity(chestPos);
                    var stack = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath(ns, items.get(i))));
                    stack.set(DataComponents.CUSTOM_NAME, Component.literal("old-world-" + i));
                    if (items.get(i).equals("pigmee_storage_cell")) {
                        var inv = StorageCells.getCellInventory(stack, null);
                        var key = AEItemKey.of(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ae2lt:pigmee_storage_component")));
                        require(inv != null && inv.insert(key, 83, Actionable.MODULATE, IActionSource.empty()) == 83, "cell fixture");
                    }
                    chest.setItem(i % 27, stack);
                }
                for (int i = 0; i < blocks.size(); i++) {
                    var pos = blockPos(i);
                    var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ns, blocks.get(i)));
                    var states = block.getStateDefinition().getPossibleStates();
                    var state = block.defaultBlockState();
                    level.setBlockAndUpdate(pos, state);
                    var be = level.getBlockEntity(pos);
                    if (be != null) {
                        be.getPersistentData().putInt("PigmeeMigrationSentinel", i + 100);
                        be.setChanged();
                    }
                }
                var note = new net.minecraft.nbt.CompoundTag();
                note.putInt("items", items.size()); note.putInt("blocks", blocks.size());
                Files.writeString(server.getWorldPath(LevelResource.ROOT).resolve("pigmee-fixture-counts.txt"), items.size() + "," + blocks.size());
            } else {
                require(Files.readString(server.getWorldPath(LevelResource.ROOT).resolve("pigmee-fixture-counts.txt"))
                        .equals(items.size() + "," + blocks.size()), "registry entry count changed");
                for (int i = 0; i < items.size(); i++) {
                    var chest = (ChestBlockEntity) level.getBlockEntity(new BlockPos(i / 27 * 2, 80, 0));
                    require(chest != null, "chest missing");
                    var stack = chest.getItem(i % 27);
                    require(!stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(ResourceLocation.fromNamespaceAndPath(ns, items.get(i))), "item lost: " + items.get(i));
                    require(stack.getHoverName().getString().equals("old-world-" + i), "item component lost");
                    if (items.get(i).equals("pigmee_storage_cell")) {
                        var inv = StorageCells.getCellInventory(stack, null);
                        var key = AEItemKey.of(BuiltInRegistries.ITEM.get(ResourceLocation.parse("pigmeecraft:pigmee_storage_component")));
                        require(inv != null && inv.extract(key, 100, Actionable.SIMULATE, IActionSource.empty()) == 83, "cell content lost");
                    }
                }
                for (int i = 0; i < blocks.size(); i++) {
                    var pos = blockPos(i);
                    var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath(ns, blocks.get(i)));
                    var states = block.getStateDefinition().getPossibleStates();
                    require(level.getBlockState(pos).equals(block.defaultBlockState()), "placed block/state lost: " + blocks.get(i));
                    var be = level.getBlockEntity(pos);
                    if (block.defaultBlockState().hasBlockEntity())
                        require(be != null && be.getPersistentData().getInt("PigmeeMigrationSentinel") == i + 100, "placed block entity data lost: " + blocks.get(i));
                }
            }
            server.saveEverything(true, true, true);
            LogUtils.getLogger().info("PIGMEE_WORLD_MIGRATION_OK mode={} items={} blocks={}", mode, items.size(), blocks.size());
            Files.writeString(server.getWorldPath(LevelResource.ROOT).resolve("pigmee-" + mode + "-passed.txt"), "items=" + items.size() + " blocks=" + blocks.size());
        } catch (Throwable error) {
            LogUtils.getLogger().error("PIGMEE_WORLD_MIGRATION_FAILED", error);
        } finally { server.halt(false); }
    }
    private static BlockPos blockPos(int index) { return new BlockPos(index % 10 * 3, 84, 8 + index / 10 * 3); }
    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
