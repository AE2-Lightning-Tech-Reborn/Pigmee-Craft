package com.moakiee.pigmeetech.client;

import com.moakiee.pigmeetech.client.render.FumoBlockRenderer;
import com.moakiee.pigmeetech.client.equipment.PigmeeCuriosClientBridge;
import com.moakiee.pigmeetech.client.render.PigmeeFumoAppearance;
import com.moakiee.pigmeetech.registry.PigmeeFumos;
import com.moakiee.pigmeetech.registry.PigmeeItems;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(
        modid = com.moakiee.pigmeetech.PigmeeTech.MODID,
        bus = EventBusSubscriber.Bus.MOD,
        value = Dist.CLIENT)
public final class PigmeeClientSetup {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        event.enqueueWork(
                () -> {
                    if (net.neoforged.fml.ModList.get().isLoaded("curios"))
                        PigmeeCuriosClientBridge.registerRenderers();
                    FumoBlockRenderer.registerAppearance(
                            PigmeeFumos.RAINBOW_PIGMEE_FUMO.get(), PigmeeFumoAppearance::render);
                    if (com.moakiee.pigmeetech.integration.PigmeeCompat.hasLightningTech()) FumoBlockRenderer.registerAppearance(
                            PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO.get(),
                            PigmeeFumoAppearance::render);
                    appeng.api.client.StorageCellModels.registerModel(
                            PigmeeItems.PIGMEE_STORAGE_CELL.get(),
                            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(
                                    "pigmeetech", "block/drive/cells/pigmee_storage_cell"));
                });
    }

    @SubscribeEvent
    public static void colors(RegisterColorHandlersEvent.Item event) {
        event.register(
                (stack, tintIndex) ->
                        net.minecraft.util.FastColor.ARGB32.opaque(
                                appeng.items.storage.BasicStorageCell.getColor(stack, tintIndex)),
                PigmeeItems.PIGMEE_STORAGE_CELL.get());
    }
}
