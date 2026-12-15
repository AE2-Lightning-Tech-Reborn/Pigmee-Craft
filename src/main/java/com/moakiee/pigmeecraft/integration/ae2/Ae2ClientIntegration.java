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
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

public final class Ae2ClientIntegration {
    public static void setup() {
        appeng.api.client.StorageCellModels.registerModel(
                Ae2Items.PIGMEE_STORAGE_CELL.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        "pigmeecraft", "block/drive/cells/pigmee_storage_cell"));
        appeng.api.client.StorageCellModels.registerModel(
                Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.get(),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                        "pigmeecraft", "block/drive/cells/advanced_pigmee_storage_cell"));
    }
    public static void colors(RegisterColorHandlersEvent.Item event) {
        event.register(
                (stack, tintIndex) ->
                        net.minecraft.util.FastColor.ARGB32.opaque(
                                appeng.items.storage.BasicStorageCell.getColor(stack, tintIndex)),
                Ae2Items.PIGMEE_STORAGE_CELL.get());
        event.register((stack, tintIndex) -> tintIndex == 0 ? 0xFFFFCC88
                        : net.minecraft.util.FastColor.ARGB32.opaque(
                                appeng.items.storage.BasicStorageCell.getColor(stack, tintIndex)),
                Ae2Items.ADVANCED_PIGMEE_STORAGE_CELL.get());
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
    public static void models(ModelEvent.RegisterAdditional event) {
        event.register(PigmeeMolecularAssemblerRenderer.LIGHTS_MODEL);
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
