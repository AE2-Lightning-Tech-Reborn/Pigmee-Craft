package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.config.PigmeeCommonConfig;
import com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import com.moakiee.pigmeecraft.workstation.PigmeeMiningAccess;
import com.moakiee.pigmeecraft.workstation.PigmeeRemoteView;
import com.moakiee.pigmeecraft.workstation.PigmeeWorkstationRuntime;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class PigmeeWorkstationConfigEnabledGameTests {
    @GameTest(templateNamespace = "pigmeecraft", template = "pigmee_station_empty", timeoutTicks = 40)
    public static void configEnabledRegistersItemsRecipesCommandsMixinsAndRemoteView(GameTestHelper h) {
        h.assertTrue(System.getProperty(PigmeeWorkstationStartup.LEGACY_ENABLE_PROPERTY) == null,
                "must be enabled purely via pigmeecraft-common.toml without legacy JVM property");
        h.assertTrue(PigmeeWorkstationStartup.enabled(), "workstation startup flag enabled from config");
        h.assertTrue(PigmeeCommonConfig.workstationEnabled(), "common config reflects enabled = true");
        h.assertTrue(PigmeeWorkstationRuntime.enabled(), "workstation runtime active");
        h.assertTrue(!PigmeeCommonConfig.serverHttpEnabled() && !PigmeeCommonConfig.allowOfflineWorkstationTasks(),
                "default workstation keeps HTTP and offline tasks disabled");
        h.assertTrue(PigmeeRemoteView.enabled(), "remoteView defaults to true when enabled via config");

        h.assertTrue(PigmeeItems.PIGMEE_REMOTE_CONTROL != null, "remote control holder registered");
        h.assertTrue(PigmeeItems.PIGMEE_CARRIER != null, "carrier holder registered");
        h.assertTrue(BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id("pigmee_remote_control")),
                "remote control item registered");
        h.assertTrue(BuiltInRegistries.ITEM.containsKey(PigmeeCraft.id("pigmee_carrier")),
                "carrier item registered");

        var server = h.getLevel().getServer();
        var recipes = server.getRecipeManager();
        h.assertTrue(recipes.byKey(PigmeeCraft.id("pigmee_remote_control")).isPresent(),
                "remote control survival recipe loaded");
        h.assertTrue(recipes.byKey(PigmeeCraft.id("pigmee_carrier")).isPresent(),
                "carrier survival recipe loaded");

        var root = server.getCommands().getDispatcher().getRoot();
        h.assertTrue(root.getChild("pigmee_workstation") != null,
                "pigmee_workstation command registered");
        h.assertTrue(root.getChild("pigmee_p0") != null,
                "pigmee_p0 compatibility alias registered");

        h.assertTrue(PigmeeMiningAccess.class.isAssignableFrom(ServerPlayerGameMode.class),
                "workstation ServerPlayerGameMode mixin applied when enabled");
        h.assertTrue(PigmeeWorkstationRuntime.manager(server) != null,
                "workstation runtime manager initialized via programmatic event registration");

        h.succeed();
    }
}
