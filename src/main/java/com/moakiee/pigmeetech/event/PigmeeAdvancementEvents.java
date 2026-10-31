package com.moakiee.pigmeetech.event;

import com.moakiee.ae2lt.api.event.MysteriousCellInspectEvent;
import com.moakiee.ae2lt.item.FixedInfiniteCellItem;
import com.moakiee.pigmeetech.PigmeeTech;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(modid = PigmeeTech.MODID)
public final class PigmeeAdvancementEvents {
    @SubscribeEvent
    public static void inspect(MysteriousCellInspectEvent event) {
        if (!FixedInfiniteCellItem.hasType(event.stack())) return;
        switch (FixedInfiniteCellItem.CellOutcome.fromTypeId(
                FixedInfiniteCellItem.getType(event.stack()))) {
            case HIGH_VOLTAGE ->
                    award(event, "thunderstorm_generator", "obtain_infinite_high_voltage");
            case EXTREME_HIGH_VOLTAGE ->
                    award(event, "thunderstorm_generator", "obtain_infinite_extreme_high_voltage");
            case LIGHTNING_COLLAPSE_MATRIX ->
                    award(event, "observable_black_hole", "obtain_infinite_collapse_matrix");
            default -> {}
        }
    }

    private static void award(MysteriousCellInspectEvent event, String path, String criterion) {
        var advancement =
                event.player().server.getAdvancements().get(PigmeeTech.id("main/" + path));
        if (advancement != null) event.player().getAdvancements().award(advancement, criterion);
    }
}
