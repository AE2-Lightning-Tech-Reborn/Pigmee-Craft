package com.moakiee.pigmeecraft.config;

import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.mojang.logging.LogUtils;

import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Copies extracted settings once, before Forge corrects the old LT configuration. */
public final class PigmeeConfigMigration {
    private PigmeeConfigMigration() {}

    public static void runIfNeeded() {
        try {
            migrate(FMLPaths.CONFIGDIR.get());
        } catch (Exception error) {
            LogUtils.getLogger().warn("Could not migrate the Pigmee settings from LT", error);
        }
    }

    static void migrate(Path directory) {
        Path source = directory.resolve("ae2lt-common.toml");
        Path target = directory.resolve("pigmeecraft-common.toml");
        if (!Files.isRegularFile(source) || Files.exists(target)) return;
        try (var old = CommentedFileConfig.builder(source).sync().build();
                var replacement = CommentedFileConfig.builder(target).sync().build()) {
            old.load();
            var fields =
                    Map.of(
                            "easterEgg.eastereggweight", "research.eastereggweight",
                            "easterEgg.eastereggweights", "research.eastereggweights",
                            "pigmeeFumo.giftOnFirstJoin", "pigmeeFumo.giftOnFirstJoin");
            for (var field : fields.entrySet()) {
                Object value = old.get(field.getKey());
                if (value != null) replacement.set(field.getValue(), value);
            }
            if (!replacement.isEmpty()) replacement.save();
        }
    }
}
