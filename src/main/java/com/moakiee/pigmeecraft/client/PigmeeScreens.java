package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraft.client.gui.screens.MenuScreens;

public final class PigmeeScreens {
    private PigmeeScreens() {}

    public static void register() {
        MenuScreens.register(com.moakiee.pigmeecraft.menu.PigmeeBankMenu.TANK_TYPE,
                com.moakiee.pigmeecraft.client.machine.PigmeeBankScreen::new);
        MenuScreens.register(com.moakiee.pigmeecraft.menu.PigmeeBankMenu.TYPE,
                com.moakiee.pigmeecraft.client.machine.PigmeeBankScreen::new);
        MenuScreens.register(com.moakiee.pigmeecraft.registry.PigmeeMenuTypes.PIGMEE_DIMENSION.get(),
                com.moakiee.pigmeecraft.client.PigmeeDimensionScreen::new);
        if (PigmeeCompat.hasAe2()) Ae2ClientIntegration.screens();
    }
}
