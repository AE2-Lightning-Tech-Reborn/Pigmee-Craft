package com.moakiee.pigmeecraft.config;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class PigmeeCommonConfig {
    public static final int MAX_ACTIVE_WORKSTATION_ACTORS = 1024;
    public static final double DEFAULT_CATACLYSM_BOSS_PIGMEE_DROP_CHANCE = 0.25D;
    public static final ForgeConfigSpec SPEC;
    private static final Values VALUES;

    private static final List<String> DEFAULT_EASTER_EGG_WEIGHTS =
            List.of(
                    "avaritia:infinity_ingot=1200",
                    "mekanism_extras:qio_drive_singularity=1200",
                    "modern_industrialization:quantum_upgrade=1200",
                    "bigreactors:inanite_block=776",
                    "draconicevolution:chaotic_core=760",
                    "occultism:celestial_chalice=744",
                    "appflux:core_256m=460",
                    "advanced_ae:data_entangler=455",
                    "advanced_ae:quantum_multi_threader=445",
                    "megacells:cell_component_256m=440",
                    "ae2omnicells:quantum_omni_cell_component_256m=435",
                    "mekanism_extras:infinite_induction_cell=415",
                    "mekanism_extras:infinite_induction_provider=415",
                    "mekanism:pellet_antimatter=252",
                    "mekanism_extras:infinite_control_circuit=240",
                    "ars_nouveau:wilden_tribute=204",
                    "minecraft:elytra=138",
                    "minecraft:heavy_core=132",
                    "minecraft:dragon_head=114",
                    "ae2:256k_crafting_storage=98",
                    "mekanism:ultimate_induction_cell=76",
                    "mekanism:ultimate_induction_provider=76",
                    "pneumaticcraft:micromissiles=72",
                    "minecraft:dragon_egg=54",
                    "minecraft:heart_of_the_sea=40",
                    "minecraft:echo_shard=36",
                    "minecraft:nether_star=32",
                    "minecraft:torchflower=8",
                    "minecraft:recovery_compass=7",
                    "minecraft:slime_ball=4");
    private static final Set<ResourceLocation> DEFAULT_EASTER_EGG_CANDIDATE_IDS =
            Set.copyOf(
                    DEFAULT_EASTER_EGG_WEIGHTS.stream()
                            .map(
                                    entry ->
                                            new ResourceLocation(
                                                    entry.substring(0, entry.lastIndexOf('='))))
                            .toList());

    static {
        var builder = new ForgeConfigSpec.Builder();
        VALUES = new Values(builder);
        SPEC = builder.build();
    }

    public static int easterEggWeight() {
        return VALUES.easterEggWeight.get();
    }

    public static boolean workstationEnabled() { return VALUES.workstationEnabled.get(); }
    public static boolean workstationRemoteView() { return VALUES.workstationRemoteView.get(); }
    public static int maxOwnedWorkstationActors() { return VALUES.maxOwnedWorkstationActors.get(); }
    public static int maxActiveWorkstationActors() { return VALUES.maxActiveWorkstationActors.get(); }
    public static int workstationIdleGraceTicks() { return VALUES.workstationIdleGraceTicks.get(); }
    public static boolean allowOfflineWorkstationTasks() { return VALUES.allowOfflineWorkstationTasks.get(); }
    public static boolean broadcastWorkstationDeaths() { return VALUES.broadcastWorkstationDeaths.get(); }
    public static boolean serverHttpEnabled() { return SPEC.isLoaded() && VALUES.serverHttpEnabled.get(); }
    public static int serverHttpPort() { return SPEC.isLoaded() ? VALUES.serverHttpPort.get() : 8765; }
    public static String serverHttpCredentialsFile() {
        return SPEC.isLoaded() ? VALUES.serverHttpCredentialsFile.get() : "pigmeecraft-workstation-credentials.json";
    }

    public static Map<ResourceLocation, Integer> easterEggWeights() {
        Map<ResourceLocation, Integer> parsed = new LinkedHashMap<>();
        for (String entry : VALUES.easterEggWeights.get()) {
            int separator = entry.lastIndexOf('=');
            if (separator <= 0 || separator == entry.length() - 1) {
                continue;
            }
            ResourceLocation id = ResourceLocation.tryParse(entry.substring(0, separator).strip());
            if (id == null) {
                continue;
            }
            try {
                parsed.put(
                        com.moakiee.pigmeecraft.migration.LegacyPigmeeIds.registryId(id),
                        Integer.parseInt(entry.substring(separator + 1).strip()));
            } catch (NumberFormatException ignored) {
                // The config spec rejects malformed entries; keep this tolerant for live reloads.
            }
        }
        return Map.copyOf(parsed);
    }

    public static boolean isDefaultEasterEggCandidate(ResourceLocation id) {
        return DEFAULT_EASTER_EGG_CANDIDATE_IDS.contains(id);
    }

    public static boolean pigmeeFumoGiftOnFirstJoin() {
        return VALUES.pigmeeFumoGiftOnFirstJoin.get();
    }

    public static long bankTimeScaleTicks() {
        return VALUES.bankTimeScaleTicks.get();
    }

    public static int maxOwnedPigmeeDimensionsPerPlayer() {
        return VALUES.maxOwnedPigmeeDimensionsPerPlayer.get();
    }

    public static double cataclysmBossPigmeeDropChance() {
        return SPEC.isLoaded()
                ? VALUES.cataclysmBossPigmeeDropChance.get()
                : DEFAULT_CATACLYSM_BOSS_PIGMEE_DROP_CHANCE;
    }

    private static boolean isEasterEggWeightEntry(Object value) {
        if (!(value instanceof String text)) {
            return false;
        }
        int separator = text.lastIndexOf('=');
        if (separator <= 0
                || separator == text.length() - 1
                || ResourceLocation.tryParse(text.substring(0, separator).strip()) == null) {
            return false;
        }
        try {
            int weight = Integer.parseInt(text.substring(separator + 1).strip());
            return weight >= 1 && weight <= 1_000_000;
        } catch (NumberFormatException ignored) {
            return false;
        }
    }

    private static final class Values {
        private final ForgeConfigSpec.IntValue easterEggWeight;
        private final ForgeConfigSpec.ConfigValue<List<? extends String>> easterEggWeights;
        private final ForgeConfigSpec.BooleanValue pigmeeFumoGiftOnFirstJoin;
        private final ForgeConfigSpec.DoubleValue cataclysmBossPigmeeDropChance;
        private final ForgeConfigSpec.IntValue bankTimeScaleTicks;
        private final ForgeConfigSpec.IntValue maxOwnedPigmeeDimensionsPerPlayer;
        private final ForgeConfigSpec.BooleanValue workstationEnabled;
        private final ForgeConfigSpec.BooleanValue workstationRemoteView;
        private final ForgeConfigSpec.IntValue maxOwnedWorkstationActors;
        private final ForgeConfigSpec.IntValue maxActiveWorkstationActors;
        private final ForgeConfigSpec.IntValue workstationIdleGraceTicks;
        private final ForgeConfigSpec.BooleanValue allowOfflineWorkstationTasks;
        private final ForgeConfigSpec.BooleanValue broadcastWorkstationDeaths;
        private final ForgeConfigSpec.BooleanValue serverHttpEnabled;
        private final ForgeConfigSpec.IntValue serverHttpPort;
        private final ForgeConfigSpec.ConfigValue<String> serverHttpCredentialsFile;

        Values(ForgeConfigSpec.Builder builder) {
            builder.push("workstation");
            workstationEnabled = builder.comment(
                            "Enable the Pigmee Remote Workstation module (items, recipes, network channels, commands, chunk tickets, and mixins).",
                            "Enabled by default. Requires a full game/server restart to take effect.")
                    .worldRestart()
                    .define("enabled", PigmeeWorkstationStartup.DEFAULT_ENABLED);
            workstationRemoteView = builder.comment(
                            "Enable same-dimension and cross-dimension remote camera/chunk viewing while controlling a Pigmee workstation.",
                            "Applies when workstation.enabled = true. Requires a full game/server restart to take effect.")
                    .worldRestart()
                    .define("remoteView", true);
            maxOwnedWorkstationActors = builder.comment("Maximum active, dormant or quarantined workstation identities per owner. Death and verified rolled-back activation records do not consume this quota.")
                    .defineInRange("maxOwnedActors", 8, 1, 256);
            maxActiveWorkstationActors = builder.comment("Maximum concurrently active workstation bodies across this server.")
                    .defineInRange("maxActiveActors", 64, 1, MAX_ACTIVE_WORKSTATION_ACTORS);
            workstationIdleGraceTicks = builder.comment("Uncontrolled ticks before a body is saved and parked. Zero keeps idle bodies active.")
                    .defineInRange("idleGraceTicks", 1_200, 0, Integer.MAX_VALUE);
            allowOfflineWorkstationTasks = builder.comment("Allow server API controllers with explicit credential permission to work while the owner is offline. Client disconnects still revoke their leases.")
                    .define("allowOfflineTasks", false);
            broadcastWorkstationDeaths = builder.comment("Broadcast confirmed Pigmee workstation death dimension and coordinates to online players.")
                    .define("broadcastDeaths", true);
            builder.push("api");
            serverHttpEnabled = builder.comment(
                            "Enable the loopback-only (127.0.0.1) server HTTP/SSE/MCP gateway for AI or external automation.",
                            "Disabled by default. Requires workstation.enabled = true and a valid credentials file.")
                    .define("serverHttpEnabled", false);
            serverHttpPort = builder.comment("Loopback TCP port for the server workstation HTTP/SSE/MCP gateway.")
                    .defineInRange("serverHttpPort", 8765, 1024, 65535);
            serverHttpCredentialsFile = builder.comment(
                            "Path to the server API credentials JSON file (relative paths resolve inside config/).",
                            "Keep tokens in this separate file rather than inside pigmeecraft-common.toml.")
                    .define("credentialsFile", "pigmeecraft-workstation-credentials.json");
            builder.pop();
            builder.pop();
            builder.push("pigmeeDimensions");
            maxOwnedPigmeeDimensionsPerPlayer = builder
                    .comment("Maximum Pigmee dimensions in which a player has OWNER access. Co-ownership also counts.")
                    .defineInRange("maxOwnedPerPlayer", 2, 1, Integer.MAX_VALUE);
            builder.pop();
            builder.push("pigmeeBank");
            bankTimeScaleTicks = builder.comment(
                            "Interest time scale in server game ticks, captured for each new account.",
                            "Return ratio = 0.95 - 0.45 / (1 + elapsed / timeScaleTicks).",
                            "Default: 50% initially, 80% after ten game days; approaches 95%.",
                            "Independent of item count. Stopped servers do not accrue time.")
                    .defineInRange("timeScaleTicks", 120_000, 1, Integer.MAX_VALUE);
            builder.pop();
            builder.push("research");
            easterEggWeight =
                    builder.comment("Easter egg weight.")
                            .defineInRange("eastereggweight", 50, 0, 10000);
            easterEggWeights =
                    builder.comment("Easter egg weights. Format: item_id=weight.")
                            .defineListAllowEmpty(
                                    "eastereggweights",
                                    DEFAULT_EASTER_EGG_WEIGHTS,
                                    PigmeeCommonConfig::isEasterEggWeightEntry);
            builder.pop();
            builder.push("pigmeeFumo");
            pigmeeFumoGiftOnFirstJoin =
                    builder.comment(
                                    "Controls whether players receive a Pigmee Fumo as a gift on"
                                        + " their first login.")
                            .define("giftOnFirstJoin", true);
            builder.pop();
            builder.push("cataclysm");
            cataclysmBossPigmeeDropChance =
                    builder.comment(
                                    "Fixed drop chance (0.0 to 1.0, unaffected by Looting) for a"
                                        + " Cataclysm boss to drop its corresponding Pigmee when"
                                        + " killed by an entity with Pig Friendship.")
                            .defineInRange(
                                    "bossPigmeeDropChance",
                                    DEFAULT_CATACLYSM_BOSS_PIGMEE_DROP_CHANCE,
                                    0.0D,
                                    1.0D);
            builder.pop();
        }
    }
}
