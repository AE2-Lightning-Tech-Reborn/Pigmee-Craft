package com.moakiee.pigmeecraft.client;

import appeng.client.gui.style.StyleManager;

import com.moakiee.pigmeecraft.client.machine.PigmeeMolecularAssemblerScreen;
import com.moakiee.pigmeecraft.client.machine.PigmeeSynthesisStationScreen;
import com.moakiee.pigmeecraft.client.provider.PigmeePatternProviderScreen;
import com.moakiee.pigmeecraft.menu.PigmeeMolecularAssemblerMenu;
import com.moakiee.pigmeecraft.menu.PigmeePatternProviderMenu;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

/** Client event: binds MenuType to Screen. */
@EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PigmeeScreens {
    @SubscribeEvent
    public static void register(
            net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        event.register(com.moakiee.pigmeecraft.menu.PigmeeBankMenu.TANK_TYPE,
                com.moakiee.pigmeecraft.client.machine.PigmeeBankScreen::new);
        event.register(com.moakiee.pigmeecraft.menu.PigmeeBankMenu.TYPE,
                com.moakiee.pigmeecraft.client.machine.PigmeeBankScreen::new);
        event.register(
                PigmeePatternProviderMenu.TYPE, PigmeeScreens::createPigmeePatternProviderScreen);
        event.register(
                PigmeeMolecularAssemblerMenu.TYPE,
                PigmeeScreens::createPigmeeMolecularAssemblerScreen);
        event.register(
                PigmeeSynthesisStationMenu.TYPE, PigmeeScreens::createPigmeeSynthesisStationScreen);
    }

    private static PigmeePatternProviderScreen createPigmeePatternProviderScreen(
            PigmeePatternProviderMenu menu, Inventory inv, Component title) {
        var style = StyleManager.loadStyleDoc("/screens/pigmee_pattern_provider.json");
        return new PigmeePatternProviderScreen(menu, inv, title, style);
    }

    private static PigmeeMolecularAssemblerScreen createPigmeeMolecularAssemblerScreen(
            PigmeeMolecularAssemblerMenu menu, Inventory inv, Component title) {
        var style = StyleManager.loadStyleDoc("/screens/pigmee_molecular_assembler.json");
        return new PigmeeMolecularAssemblerScreen(menu, inv, title, style);
    }

    private static PigmeeSynthesisStationScreen createPigmeeSynthesisStationScreen(
            PigmeeSynthesisStationMenu menu, Inventory inv, Component title) {
        var style = StyleManager.loadStyleDoc("/screens/pigmee_synthesis_station.json");
        style.getTerminalStyle().setSupportsAutoCrafting(false);
        return new PigmeeSynthesisStationScreen(menu, inv, title, style);
    }
}
