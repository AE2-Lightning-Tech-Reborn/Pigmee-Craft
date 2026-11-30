package com.moakiee.pigmeecraft.logic.research;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class HyperdimensionalPigmeeResearchContractTest {
    @Test
    void noteCombinesThreeGuaranteedAe2ltItemsWithSixWeightedDraws() throws Exception {
        String generator = readJava("ResearchNoteGenerator.java");

        assertTrue(generator.contains("RitualGoal.HYPERDIMENSIONAL_PIGMEE"));
        assertTrue(generator.contains("item(\"pigmee_core\")"));
        assertTrue(generator.contains("item(\"module_overload_protection\")"));
        assertTrue(generator.contains("item(\"module_phase_lock\")"));
        assertTrue(generator.contains("private static final int RANDOM_ITEM_COUNT = 6"));
        assertTrue(generator.contains("PigmeeCommonConfig.easterEggWeights()"));
        assertTrue(generator.contains("configuredAvailableCandidates()"));
        assertTrue(generator.contains("weightedPickAvailable(RANDOM_ITEM_COUNT, random)"));
        assertTrue(generator.contains("shuffle(randomSelected, random)"));
        assertTrue(generator.contains("selected.addAll(randomSelected)"));
        assertFalse(generator.contains("shuffle(selected, random)"));
        assertFalse(generator.contains("RANDOM_CANDIDATES"));
    }

    @Test
    void successfulLightningRitualAlwaysCreatesTheHyperdimensionalPigmee() throws Exception {
        String ritual = readJava("ResearchRitualService.java");
        String ionizer = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/event/PigmeeLightningEvents.java"));
        String rewardEntity = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/entity/RitualHyperdimensionalPigmeeEntity.java"));
        String renderer = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/client/render/RitualHyperdimensionalPigmeeRenderer.java"));
        String burstPacket = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/network/RitualItemBurstPacket.java"));
        String burstClient = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/network/RitualItemBurstClientBridge.java"));
        String networking = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/network/PigmeeNetwork.java"));
        String bootstrap = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/PigmeeCraft.java"));

        assertTrue(ritual.contains("new ItemStack(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get())"));
        assertTrue(ritual.contains("new RitualHyperdimensionalPigmeeEntity("));
        assertFalse(ritual.contains("FixedInfiniteCellItem"));
        assertTrue(ritual.contains("markRitualLightning(LightningBolt lightningBolt, BlockPos ionizerPos)"));
        assertTrue(ritual.contains("data.getBoolean(TAG_RITUAL_LIGHTNING)"));
        assertTrue(ritual.contains("BlockPos.of(data.getLong(TAG_RITUAL_IONIZER_POS))"));
        assertTrue(ionizer.contains("ResearchRitualService.handleLightning(level, bolt)"));
        String ritualMixin = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/mixin/lt/PigmeeResearchRitualMixin.java"));
        assertTrue(ritualMixin.contains("com.moakiee.ae2lt.logic.research.ResearchRitualService"));
        assertTrue(ritualMixin.contains("ResearchRitualService.markRitualLightning(lightningBolt, ionizerPos)"));
        assertTrue(ritual.contains("matchesDropOrder(candidates, note.recipeItems())"));
        assertTrue(ritual.contains("actualTickGroup"));
        assertTrue(ritual.contains("sameMultiset(actualTickGroup, expectedOrder.subList(start, end))"));
        assertFalse(ritual.contains("thenComparingInt(ItemEntity::getId)"));
        assertTrue(rewardEntity.contains("public static final int CEREMONY_TICKS = 100"));
        assertTrue(rewardEntity.contains("FIRST_BURST_REMAINING = 80"));
        assertTrue(rewardEntity.contains("SECOND_BURST_REMAINING = 50"));
        assertTrue(rewardEntity.contains("THIRD_BURST_REMAINING = 20"));
        assertTrue(rewardEntity.contains("new RitualItemBurstPacket(getId(), stage)"));
        assertFalse(rewardEntity.contains("broadcastEntityEvent(this, (byte) 35)"));
        assertTrue(networking.contains("RitualItemBurstPacket::handle"));
        assertTrue(burstPacket.contains("public static final byte PIGMEE_CORE = 0"));
        assertTrue(burstPacket.contains("public static final byte UNDYING_MODULE = 1"));
        assertTrue(burstPacket.contains("public static final byte PHASE_LOCK_MODULE = 2"));
        assertTrue(burstClient.contains("new ItemStack(PigmeeItems.PIGMEE_CORE.get())"));
        assertTrue(burstClient.contains("new ItemStack(ModItems.CELESTWEAVE_SUBMODULE_OVERLOAD_PROTECTION.get())"));
        assertTrue(burstClient.contains("new ItemStack(ModItems.CELESTWEAVE_SUBMODULE_PHASE_LOCK.get())"));
        assertTrue(burstClient.contains("displayItemActivation(activationItem)"));
        assertTrue(burstClient.contains("ParticleTypes.TOTEM_OF_UNDYING"));
        assertTrue(rewardEntity.contains("setPickUpDelay(CEREMONY_TICKS)"));
        assertTrue(rewardEntity.contains("setNoPickUpDelay()"));
        assertTrue(rewardEntity.contains("public void playerTouch(Player player)"));
        assertTrue(rewardEntity.contains("getItem().getCount() < countBefore"));
        assertTrue(rewardEntity.contains("awardPickupAdvancement(serverPlayer)"));
        assertTrue(renderer.contains("getCeremonyScale(partialTick)"));
        assertFalse(bootstrap.contains("ResearchNoteModulationHandler"));
        assertFalse(Files.exists(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/logic/research/ResearchNoteModulationHandler.java")));
        assertFalse(Files.exists(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/logic/research/NoteModulationCatalysts.java")));
    }

    @Test
    void claimingTheRitualRewardGrantsAHiddenAdvancement() throws Exception {
        String advancement = Files.readString(Path.of(
                "src/main/resources/data/pigmeecraft/advancements/main/hyperdimensional_pigmee.json"));
        String chinese = Files.readString(Path.of(
                "src/main/resources/assets/pigmeecraft/lang/zh_cn.json"));

        assertTrue(advancement.contains("\"parent\": \"ae2lt:main/lightning_collapse_matrix\""));
        assertTrue(advancement.contains("\"trigger\": \"minecraft:impossible\""));
        assertTrue(advancement.contains("\"hidden\": true"));
        assertTrue(advancement.contains("\"claim_ritual_pigmee\""));
        assertTrue(chinese.contains("\"advancements.pigmeecraft.hyperdimensional_pigmee.title\": \"这是……猪咪？？？\""));
    }

    @Test
    void hiddenGuideHasNoNavigationButUsesTheNativeGuideHotkeyItemIndex() throws Exception {
        Path englishPath = Path.of(
                "src/main/resources/resourcepacks/guide_ae2lt/assets/pigmeecraft/guides/pigmeecraft/guide/hidden/hyperdimensional-pigmee.md");
        Path chinesePath = Path.of(
                "src/main/resources/resourcepacks/guide_ae2lt/assets/pigmeecraft/guides/pigmeecraft/guide/_zh_cn/hidden/hyperdimensional-pigmee.md");
        String english = Files.readString(englishPath);
        String chinese = Files.readString(chinesePath);
        String fumos = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/registry/PigmeeFumos.java"));

        assertTrue(english.startsWith("---"));
        assertTrue(chinese.startsWith("---"));
        assertTrue(english.contains("item_ids:"));
        assertTrue(chinese.contains("item_ids:"));
        assertTrue(english.contains("pigmeecraft:hyperdimensional_pigmee_fumo"));
        assertTrue(chinese.contains("pigmeecraft:hyperdimensional_pigmee_fumo"));
        assertFalse(english.contains("navigation:"));
        assertFalse(chinese.contains("navigation:"));
        assertFalse(english.contains("<ItemLink"));
        assertFalse(chinese.contains("<ItemLink"));
        assertFalse(english.contains("item entities"));
        assertFalse(english.contains("game tick"));
        assertFalse(chinese.contains("物品实体"));
        assertFalse(chinese.contains("游戏刻"));
        assertTrue(chinese.contains("完成一次跨越界限的转换"));
        assertTrue(chinese.contains("变回普通猪咪"));
        assertTrue(fumos.contains("new FumoBlockItem("));
        assertFalse(Files.exists(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/item/HyperdimensionalPigmeeFumoItem.java")));
    }

    private static String readJava(String filename) throws Exception {
        return Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/logic/research", filename));
    }
}
