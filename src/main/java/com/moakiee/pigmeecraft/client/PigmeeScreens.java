package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = "pigmeecraft", bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class PigmeeScreens {
    @SubscribeEvent
    public static void register(RegisterMenuScreensEvent event) {
        event.register(com.moakiee.pigmeecraft.menu.PigmeeBankMenu.TANK_TYPE,
                com.moakiee.pigmeecraft.client.machine.PigmeeBankScreen::new);
        event.register(com.moakiee.pigmeecraft.menu.PigmeeBankMenu.TYPE,
                com.moakiee.pigmeecraft.client.machine.PigmeeBankScreen::new);
        event.register(com.moakiee.pigmeecraft.registry.PigmeeMenuTypes.PIGMEE_DIMENSION.get(),
                com.moakiee.pigmeecraft.client.PigmeeDimensionScreen::new);
        if (PigmeeCompat.hasAe2()) Ae2ClientIntegration.screens(event);
    }
}
