package com.moakiee.pigmeecraft.debug;
import java.util.*;
import net.minecraft.world.item.ItemStack;
import com.moakiee.pigmeecraft.registry.PigmeeItems;
import net.minecraft.gametest.framework.*;
import net.neoforged.neoforge.gametest.*;
@GameTestHolder("pigmeecraft")
@PrefixGameTestTemplate(false)
public final class LegacyNoteGameTests {
@GameTest(templateNamespace = "ae2lt", template = "workstation_test")
    public static void legacyResearchNotesStillRequestTheRenamedRitualItem(GameTestHelper h) {
        var ids = new java.util.ArrayList<net.minecraft.resources.ResourceLocation>();
        ids.add(net.minecraft.resources.ResourceLocation.parse("pigmeecraft:pigmee_core"));
        ids.add(net.minecraft.resources.ResourceLocation.parse("ae2lt:module_undying"));
        ids.add(net.minecraft.resources.ResourceLocation.parse("ae2lt:module_phase_lock"));
        for (String id : List.of("stone", "dirt", "sand", "gravel", "apple", "diamond")) {
            ids.add(net.minecraft.resources.ResourceLocation.withDefaultNamespace(id));
        }
        var descriptions = ids.stream().map(id -> "item." + id.getNamespace() + "." + id.getPath()).toList();
        var seed = UUID.randomUUID();
        var note = new ItemStack(PigmeeItems.RESEARCH_NOTE.get());
        new com.moakiee.pigmeecraft.logic.research.ResearchNoteData(seed,
                com.moakiee.pigmeecraft.logic.research.RitualGoal.HYPERDIMENSIONAL_PIGMEE,
                ids, descriptions, true).writeTo(note);
        var migrated = com.moakiee.pigmeecraft.logic.research.ResearchNoteData.read(note);
        h.assertTrue(migrated != null && migrated.ritualSeed().equals(seed) && migrated.consumed(),
                "note seed/completion changed");
        h.assertTrue(migrated.recipeItems().get(1).toString().equals("ae2lt:module_overload_protection"),
                "old note cannot match the renamed item in ritual comparisons");
        h.assertTrue(migrated.descriptionKeys().get(1).equals("item.ae2lt.module_overload_protection"),
                "old note still renders an obsolete translation key");
        h.assertTrue(migrated.recipeItems().subList(2, 9).equals(ids.subList(2, 9)), "ritual order changed");
        com.moakiee.pigmeecraft.item.ResearchNoteItem.applyGeneratedState(note, migrated);
        h.assertTrue(!note.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().toString().contains("module_undying"),
                "reopening the note did not save canonical IDs");
        h.succeed();
    }

}
