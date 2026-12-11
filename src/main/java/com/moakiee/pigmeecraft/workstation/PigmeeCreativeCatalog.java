package com.moakiee.pigmeecraft.workstation;

import com.moakiee.pigmeecraft.mixin.workstation.PigmeeCreativeTabAccessor;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackLinkedSet;
import net.neoforged.neoforge.event.EventHooks;

/** Per-server snapshots; never rebuild the tabs shared with an integrated client. */
final class PigmeeCreativeCatalog {
    static final int MAX_ENTRIES = 16384;
    private HolderLookup.Provider registries;
    private FeatureFlagSet features;
    private List<ItemStack> entries;
    private boolean building;

    void invalidate() { entries = null; }

    List<ItemStack> entries(PigmeeServerPlayer actor) {
        if (!PigmeeCreativeMenu.permitted(actor)) throw new IllegalStateException("Creative Pigmee required");
        var provider = actor.registryAccess(); var flags = actor.level().enabledFeatures();
        if (entries != null && registries == provider && flags.equals(features)) return entries;
        if (building) throw new IllegalStateException("Creative catalog build already in progress");
        building = true;
        try {
            var unique = ItemStackLinkedSet.createTypeAndComponentsSet();
            // Pigmee never has administrator permissions, including its creative kind.
            var params = new CreativeModeTab.ItemDisplayParameters(flags, false, provider);
            for (var tab : BuiltInRegistries.CREATIVE_MODE_TAB) {
                if (tab.getType() != CreativeModeTab.Type.CATEGORY) continue;
                var key = BuiltInRegistries.CREATIVE_MODE_TAB.getResourceKey(tab).orElseThrow();
                EventHooks.onCreativeModeTabBuildContents(tab, key,
                        ((PigmeeCreativeTabAccessor) tab).pigmeecraft$displayGenerator(), params,
                        (stack, visibility) -> {
                            if (!stack.isEmpty() && stack.getCount() == 1 && stack.isItemEnabled(flags)) {
                                unique.add(stack.copy());
                                if (unique.size() > MAX_ENTRIES) throw new IllegalStateException("Creative catalog exceeds " + MAX_ENTRIES + " entries");
                            }
                        });
                if (!PigmeeCreativeMenu.permitted(actor)) throw new IllegalStateException("Creative control revoked while building catalog");
            }
            registries = provider; features = flags; entries = List.copyOf(unique);
            return entries;
        } finally { building = false; }
    }
}
