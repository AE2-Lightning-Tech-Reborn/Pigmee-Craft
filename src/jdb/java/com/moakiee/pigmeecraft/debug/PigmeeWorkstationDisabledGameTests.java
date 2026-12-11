package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.workstation.PigmeeMiningAccess;
import com.moakiee.pigmeecraft.workstation.PigmeeRemoteView;
import com.moakiee.pigmeecraft.workstation.PigmeeWorkstationRuntime;
import java.util.Arrays;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.players.PlayerList;
import net.minecraft.server.players.SleepStatus;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeWorkstationDisabledGameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 40)
    public static void defaultDisabledRegistersNoItemsRecipesCommandsOrMixins(GameTestHelper h) {
        h.assertTrue(!PigmeeWorkstationStartup.enabled(), "workstation startup flag defaults to false");
        h.assertTrue(!PigmeeCommonConfig.workstationEnabled(), "workstation common config defaults to false");
        h.assertTrue(!PigmeeWorkstationRuntime.enabled(), "workstation runtime defaults to false");
        h.assertTrue(!PigmeeRemoteView.enabled(), "workstation remoteView stays false when module is disabled");

        h.assertTrue(PigmeeItems.PIGMEE_REMOTE_CONTROL == null, "remote control holder stays null when disabled");
        h.assertTrue(PigmeeItems.PIGMEE_CARRIER == null, "carrier holder stays null when disabled");
        h.assertTrue(!BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id("pigmee_remote_control")),
                "remote control item is not registered when disabled");
        h.assertTrue(!BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id("pigmee_carrier")),
                "carrier item is not registered when disabled");

        var server = h.getLevel().getServer();
        var recipes = server.getRecipeManager();
        h.assertTrue(recipes.byKey(PigmeeCraft.id("pigmee_remote_control")).isEmpty(),
                "remote control recipe is not loaded when disabled");
        h.assertTrue(recipes.byKey(PigmeeCraft.id("pigmee_carrier")).isEmpty(),
                "carrier recipe is not loaded when disabled");

        var root = server.getCommands().getDispatcher().getRoot();
        h.assertTrue(root.getChild("pigmee_workstation") == null,
                "pigmee_workstation command is not registered when disabled");
        h.assertTrue(root.getChild("pigmee_p0") == null,
                "pigmee_p0 command alias is not registered when disabled");

        h.assertTrue(!PigmeeMiningAccess.class.isAssignableFrom(ServerPlayerGameMode.class),
                "workstation ServerPlayerGameMode mixin must not be applied when disabled");
        h.assertTrue(Arrays.stream(CreativeModeTab.class.getInterfaces())
                        .noneMatch(iface -> iface.getName().contains("PigmeeCreativeTabAccessor")),
                "workstation CreativeModeTab accessor must not be applied when disabled");
        for (Class<?> target : List.of(
                ServerPlayer.class,
                ServerPlayerGameMode.class,
                AbstractContainerMenu.class,
                ChunkMap.class,
                ServerEntity.class,
                PlayerList.class,
                SleepStatus.class)) {
            h.assertTrue(Arrays.stream(target.getDeclaredMethods())
                            .noneMatch(method -> method.getName().contains("pigmeecraft$")),
                    "no workstation mixin method should be injected into " + target.getSimpleName());
        }

        h.succeed();
    }
}
