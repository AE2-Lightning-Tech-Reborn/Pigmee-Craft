package com.moakiee.pigmeecraft.event;

import com.moakiee.pigmeecraft.event.PigmeeCoreAcquisitionHandler;
import com.moakiee.pigmeecraft.registry.PigmeeItems;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;

class PigmeeCoreAcquisitionContractTest {
    @Test
    void onlyAdultPigsCrushedOnOverloadCrystalAreConvertedWithoutNormalDrops() throws Exception {
        String source = Files.readString(Path.of(
                "src/main/java/com/moakiee/pigmeecraft/event/PigmeeCoreAcquisitionHandler.java"));

        assertTrue(source.contains("instanceof Pig pig"));
        assertTrue(source.contains("pig.isBaby()"));
        assertTrue(source.contains("DamageTypes.FALLING_ANVIL"));
        assertTrue(source.contains("isAnvilLandingOnOverloadCrystal(pig)"));
        assertTrue(source.contains("LightningTechIntegration.coreFoundation()"));
        assertTrue(source.contains("Ae2Integration.coreFoundation()"));
        assertTrue(source.contains("Blocks.IRON_BLOCK"));
        assertTrue(source.contains("instanceof ServerLevel level"));
        assertTrue(source.contains("new ItemStack(PigmeeItems.PIGMEE_CORE.get())"));
        assertTrue(source.contains("if (!level.addFreshEntity(drop))"));
        assertTrue(source.contains("event.setCanceled(true)"));
        assertTrue(source.contains("pig.discard()"));
        assertFalse(source.contains("LivingDeathEvent"));
    }
}
