package com.moakiee.pigmeecraft.debug;

import java.nio.file.Files;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;

final class PigmeeClientTestWorld {
    static void open(Minecraft minecraft, String world) {
        if (Files.exists(minecraft.gameDirectory.toPath().resolve("saves/" + world + "/level.dat"))) {
            minecraft.createWorldOpenFlows().loadLevel(minecraft.screen, world);
            return;
        }
        var rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        minecraft.createWorldOpenFlows().createFreshLevel(world,
                new LevelSettings(world, GameType.CREATIVE, false, Difficulty.NORMAL, true,
                        rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(71231, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET)
                        .getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
    }
}
