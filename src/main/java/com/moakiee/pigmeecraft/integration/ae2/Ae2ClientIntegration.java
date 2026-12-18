package com.moakiee.pigmeecraft.integration.ae2;

import appeng.client.gui.style.StyleManager;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;

import com.moakiee.pigmeecraft.client.machine.PigmeeMolecularAssemblerScreen;
import com.moakiee.pigmeecraft.client.machine.PigmeeSynthesisStationScreen;
import com.moakiee.pigmeecraft.client.provider.PigmeePatternProviderScreen;
import com.moakiee.pigmeecraft.menu.PigmeeMolecularAssemblerMenu;
import com.moakiee.pigmeecraft.menu.PigmeePatternProviderMenu;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

import com.moakiee.pigmeecraft.client.render.PigmeeMolecularAssemblerRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

public final class Ae2ClientIntegration {
    public static void setup() {
        appeng.api.client.StorageCellModels.registerModel(
                Ae2Items.PIGMEE_STORAGE_CELL.get(),
                net.minecraft.resources.Identifier.fromNamespaceAndPath(
                        "pigmeecraft", "block/drive/cells/pigmee_storage_cell"));
        appeng.api.client.StorageCellModels.registerModel(
                Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.get(),
                net.minecraft.resources.Identifier.fromNamespaceAndPath(
                        "pigmeecraft", "block/drive/cells/advanced_pigmee_storage_cell"));
    }
    public static int cellColor(net.minecraft.world.item.ItemStack stack, int tintIndex) {
        return tintIndex == 0 ? -1 : new appeng.client.item.StorageCellStateTintSource().calculate(stack, null, null);
    }
    public static void screens(net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) {
        if (PigmeeCompat.hasExactCpu()) {
            event.register(Ae2MenuTypes.BIG_MENTALMATH.get(),
                    com.moakiee.pigmeecraft.client.machine.BigMentalmathScreen::new);
        }
        event.register(
                PigmeePatternProviderMenu.TYPE, Ae2ClientIntegration::createPigmeePatternProviderScreen);
        event.register(
                PigmeeMolecularAssemblerMenu.TYPE,
                Ae2ClientIntegration::createPigmeeMolecularAssemblerScreen);
        event.register(
                PigmeeSynthesisStationMenu.TYPE, Ae2ClientIntegration::createPigmeeSynthesisStationScreen);
    }
    public static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(Ae2BlockEntities.PIGMEE_MOLECULAR_ASSEMBLER.get(), PigmeeMolecularAssemblerRenderer::new);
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
