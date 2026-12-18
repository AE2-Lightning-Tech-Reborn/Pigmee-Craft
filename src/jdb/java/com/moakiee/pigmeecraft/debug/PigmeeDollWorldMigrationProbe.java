package com.moakiee.pigmeecraft.debug;

import com.mojang.logging.LogUtils;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;

/** Registry-only fixture: also compiles against the pre-independence Pigmee addon. */
@EventBusSubscriber
public final class PigmeeDollWorldMigrationProbe {
    private static final List<String> DOLLS = List.of("pigmee_fumo", "rainbow_pigmee_fumo",
            "creative_pigmee_fumo", "winged_pigmee_fumo", "flying_pigmee_fumo");

    @SubscribeEvent
    public static void started(ServerStartedEvent event) {
        String mode = System.getProperty("pigmee.dollWorldMode", "");
        if (mode.isEmpty()) return;
        var server = event.getServer();
        try {
            var level = server.overworld();
            var chestPos = new BlockPos(0, 80, 0);
            boolean create = mode.equals("create");
            if (create) level.setBlockAndUpdate(chestPos, Blocks.CHEST.defaultBlockState());
            var chest = (ChestBlockEntity) level.getBlockEntity(chestPos);
            require(chest != null, "fixture chest missing");
            for (int i = 0; i < DOLLS.size(); i++) {
                String path = DOLLS.get(i);
                String ns = create && path.equals("pigmee_fumo") ? "ae2lt" : "pigmeecraft";
                var id = Identifier.fromNamespaceAndPath(ns, path);
                require(BuiltInRegistries.BLOCK.containsKey(id), "missing block " + id);
                var block = BuiltInRegistries.BLOCK.getValue(id);
                var state = block.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST);
                var pos = new BlockPos(i * 2, 80, 4);
                if (create) {
                    var stack = new ItemStack(BuiltInRegistries.ITEM.getValue(id));
                    stack.set(DataComponents.CUSTOM_NAME, Component.literal("item-" + path));
                    chest.setItem(i, stack);
                    level.setBlockAndUpdate(pos, state);
                    var be = level.getBlockEntity(pos);
                    require(be != null, "fixture entity missing");
                    var tag = be.saveWithFullMetadata(level.registryAccess());
                    require(tag.getStringOr("id", "").equals("ae2lt:fumo"), "fixture must use the old shared entity type");
                    tag.putString("CustomName", Component.Serializer.toJson(Component.literal("placed-" + path), level.registryAccess()));
                    tag.putBoolean("Spinning", true);
                    be.loadWithComponents(tag, level.registryAccess());
                    be.setChanged();
                } else {
                    var stack = chest.getItem(i);
                    require(BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(id), "item ID lost: " + path);
                    require(stack.getCount() == 1 && stack.getHoverName().getString().equals("item-" + path), "item data lost: " + path);
                    require(level.getBlockState(pos).equals(state), "block/facing lost: " + path);
                    var be = level.getBlockEntity(pos);
                    require(be != null, "placed entity lost: " + path);
                    var tag = be.saveWithFullMetadata(level.registryAccess());
                    require(tag.getStringOr("id", "").equals("pigmeecraft:fumo"), "entity ownership did not migrate: " + path);
                    require(tag.getBooleanOr("Spinning", false), "spin lost: " + path);
                    var name = Component.Serializer.fromJson(tag.getStringOr("CustomName", ""), level.registryAccess());
                    require(name != null && name.getString().equals("placed-" + path), "placed name lost: " + path);
                }
            }
            server.saveEverything(true, true, true);
            String result = "PASS mode=" + mode + " dolls=" + DOLLS.size();
            Files.writeString(server.getWorldPath(LevelResource.ROOT).resolve("pigmee-dolls-" + mode + ".txt"), result);
            LogUtils.getLogger().info("PIGMEE_DOLL_WORLD_MIGRATION {}", result);
        } catch (Throwable error) {
            LogUtils.getLogger().error("PIGMEE_DOLL_WORLD_MIGRATION_FAILED", error);
        } finally {
            server.halt(false);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
