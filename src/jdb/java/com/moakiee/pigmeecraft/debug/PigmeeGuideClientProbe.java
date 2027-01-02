package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideIntegration;
import guideme.Guide;
import guideme.Guides;
import guideme.GuidesCommon;
import guideme.PageAnchor;
import guideme.color.SymbolicColor;
import guideme.document.block.LytVisitor;
import guideme.document.flow.LytFlowContent;
import guideme.indices.ItemIndex;
import guideme.internal.search.GuideSearch;
import java.nio.file.Files;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/** Runs only against a disposable quick-play world; excluded from the release jar. */
@EventBusSubscriber(modid = "pigmeecraft", value = Dist.CLIENT)
public final class PigmeeGuideClientProbe {
    private static int ticks, phase;
    private static boolean done;
    private static volatile boolean reloading;
    private static volatile Throwable reloadFailure;

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("pigmee.guideClientProbe") || done) return;
        var mc = Minecraft.getInstance();
        mc.options.pauseOnLostFocus = false;
        mc.gui.toastManager().clear();
        if (mc.player == null || mc.level == null || reloading || mc.gui.overlay() != null || ++ticks % 20 != 0) return;
        try {
            require(ticks < 1400, "Timeout at phase " + phase);
            if (reloadFailure != null) throw new AssertionError("Resource reload failed", reloadFailure);
            switch (phase++) {
                case 0 -> {
                    mc.getWindow().setWindowed(1200, 900);
                    mc.options.guiScale().set(3);
                    mc.resizeGui();
                    language(mc, "en_us");
                }
                case 1 -> {
                    validate(mc, "en_us");
                    // Exercise the real guide item's use path rather than only opening its screen API.
                    var book = PigmeeGuideIntegration.createGuideItem();
                    mc.player.setItemInHand(InteractionHand.MAIN_HAND, book);
                    book.use(mc.level, mc.player, InteractionHand.MAIN_HAND);
                    require(mc.gui.screen() instanceof guideme.ui.GuideUiHost host
                            && host.getGuide() == guide(), "Guide item must open its own book");
                    open(mc, "index.md");
                }
                case 2 -> {
                    screenshot(mc, "en-home");
                    open(mc, "pigmees/rainbow.md");
                }
                case 3 -> {
                    screenshot(mc, "en-rainbow");
                    language(mc, "zh_cn");
                }
                case 4 -> {
                    validate(mc, "zh_cn");
                    open(mc, "index.md");
                }
                case 5 -> {
                    screenshot(mc, "zh-home");
                    open(mc, "getting-started.md");
                }
                case 6 -> {
                    screenshot(mc, "zh-start");
                    open(mc, "building/bank.md");
                }
                case 7 -> {
                    screenshot(mc, "zh-bank");
                    open(mc, guide().pageExists(PigmeeCraft.id("integrations/index.md")) ? "integrations/index.md" : "pigmees/world.md");
                }
                case 8 -> {
                    screenshot(mc, "zh-integrations");
                    open(mc, loaded("anvilcraft") ? "integrations/anvilcraft/transcendent-pigmee.md"
                            : loaded("create") ? "integrations/create/running-wheel.md" : "pigmees/dyes.md");
                }
                case 9 -> {
                    screenshot(mc, "zh-details");
                    open(mc, loaded("ae2") ? "integrations/ae2/autocrafting.md" : "pigmees/flight.md");
                }
                case 10 -> {
                    screenshot(mc, "zh-folders");
                    if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasExactCpu()) {
                        open(mc, "integrations/lightning-tech/big-mentalmath.md");
                    }
                }
                case 11 -> {
                    if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasExactCpu()) screenshot(mc, "zh-big-mentalmath");
                    report(mc, "PASS: independent guide, all pages compile in en_us/zh_cn, conditional navigation and text, "
                            + "conditional full-text search, item index, book recipe/components and screenshots; pages=" + guide().getPages().size());
                    done = true;
                    mc.stop();
                }
                default -> throw new AssertionError("Unexpected phase");
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            report(mc, "FAIL phase=" + phase + ": " + failure);
            done = true;
            mc.stop();
        }
    }

    private static Guide guide() {
        var guide = Guides.getById(PigmeeCraft.id("guide"));
        require(guide != null, "Independent guide is missing");
        return guide;
    }

    private static void validate(Minecraft mc, String language) throws Exception {
        var guide = guide();
        boolean integrations = loaded("ae2") || loaded("ae2lt") || loaded("create") || loaded("productivebees")
                || loaded("curios") || loaded("anvilcraft");
        require(guide.pageExists(PigmeeCraft.id("integrations/index.md")) == integrations, "Integration group visibility");
        require(guide.getNavigationTree().getRootNodes().size() == (integrations ? 4 : 3), "Unexpected navigation groups");
        for (String item : List.of("pigmee_world", "world_pigmee_fumo")) {
            var link = guide.getIndex(ItemIndex.class).get(PigmeeCraft.id(item));
            require(link != null && link.pageId().equals(PigmeeCraft.id("pigmees/world.md")), "World guide link " + item);
        }
        for (var page : guide.getPages()) {
            require(page.getLanguage().equals(language), "Missing translation: " + page.getId());
            var navigation = page.getFrontmatter().navigationEntry();
            if (navigation != null && navigation.parent() != null)
                require(guide.pageExists(navigation.parent()), "Orphan navigation: " + page.getId());
            var compiled = guide.getPage(page.getId());
            require(compiled != null, "Page cannot compile: " + page.getId());
            compiled.document().visit(new LytVisitor() {
                @Override public Result beforeFlowContent(LytFlowContent content) {
                    require(content.getStyle().color() != SymbolicColor.ERROR_TEXT,
                            "Page compilation error: " + page.getId() + " / " + compiled.document().getTextContent());
                    return Result.CONTINUE;
                }
            });
        }
        optionalPage(guide, "ae2", "integrations/ae2/storage.md", "pigmee_storage_cell");
        optionalPage(guide, "ae2", "integrations/ae2/autocrafting.md", "pigmee_mentalmath_unit");
        optionalPage(guide, "ae2", "integrations/ae2/synthesis-station.md", "pigmee_synthesis_station");
        var bi = guide.getIndex(ItemIndex.class).get(PigmeeCraft.id("big_pigmee_mentalmath_unit"));
        var biPage = PigmeeCraft.id("integrations/lightning-tech/big-mentalmath.md");
        boolean supported = com.moakiee.pigmeecraft.integration.PigmeeCompat.hasExactCpu();
        require(guide.pageExists(biPage) == supported && (bi != null) == supported
                && (!supported || bi.pageId().equals(biPage)), "BI guide registration and item index");
        optionalPage(guide, "ae2lt", "integrations/lightning-tech/crystal-catalyzer.md", "pigmee_crystal_catalyzer");
        var lightning = PigmeeCraft.id("integrations/lightning-tech/lightning-and-research.md");
        require(guide.pageExists(lightning) == loaded("ae2lt"), "Lightning perception page availability");
        if (guide.pageExists(lightning)) require(guide.getParsedPage(lightning).getFrontmatter().navigationEntry()
                .parent().equals(PigmeeCraft.id("integrations/lightning-tech/index.md")), "Lightning perception parent");
        require(guide.getIndex(ItemIndex.class).get(PigmeeCraft.id("research_note")) == null,
                "Lightning perception no longer indexes the research note");
        optionalPage(guide, "ae2lt", "hidden/hyperdimensional-pigmee.md", "hyperdimensional_pigmee_fumo");
        optionalPage(guide, "create", "integrations/create/running-wheel.md", "pigmee_running_wheel");
        optionalPage(guide, "anvilcraft", "integrations/anvilcraft/royal-pigmee.md", "royal_pigmee_fumo");
        optionalPage(guide, "anvilcraft", "integrations/anvilcraft/ember-pigmee.md", "ember_pigmee_fumo");
        optionalPage(guide, "anvilcraft", "integrations/anvilcraft/frost-pigmee.md", "frost_pigmee_fumo");
        optionalPage(guide, "anvilcraft", "integrations/anvilcraft/transcendent-pigmee.md", "transcendent_pigmee_fumo");
        optionalPage(guide, "anvilcraft", "integrations/anvilcraft/transcendent-pigmee.md", "enchanted_golden_carrot");
        require(guide.pageExists(PigmeeCraft.id("integrations/productive-bees/pig-bee.md")) == loaded("productivebees"), "PB page availability");
        for (var entry : List.of(new String[] {"ae2", "ae2"}, new String[] {"ae2lt", "lightning-tech"},
                new String[] {"create", "create"}, new String[] {"productivebees", "productive-bees"},
                new String[] {"curios", "curios"}, new String[] {"anvilcraft", "anvilcraft"})) {
            var group = PigmeeCraft.id("integrations/" + entry[1] + "/index.md");
            require(guide.pageExists(group) == loaded(entry[0]), "Mod directory availability: " + group);
            if (guide.pageExists(group)) require(guide.getParsedPage(group).getFrontmatter().navigationEntry()
                    .parent().equals(PigmeeCraft.id("integrations/index.md")), "Each mod must have its own directory");
        }
        require(guide.pageExists(PigmeeCraft.id("integrations/curios/equipment.md")) == loaded("curios"), "Curios equipment page");
        if (loaded("ae2lt")) require(guide.getParsedPage(PigmeeCraft.id("hidden/hyperdimensional-pigmee.md"))
                .getFrontmatter().navigationEntry() == null, "Hidden journal must have no navigation entry");

        var startText = guide.getPage(PigmeeCraft.id("getting-started.md")).document().getTextContent();
        if (language.equals("en_us")) {
            String foundation = "Iron Block";
            require(startText.contains(foundation), "Wrong core foundation: " + startText);
            for (String other : List.of("LT Overload Crystal Block", "AE2 Fluix Block"))
                require(!startText.contains(other), "Removed core foundation visible: " + other);
            var rainbow = guide.getPage(PigmeeCraft.id("pigmees/rainbow.md")).document().getTextContent();
            require(rainbow.contains("jeb_"), "Rainbow acquisition explanation");
            var flight = guide.getPage(PigmeeCraft.id("pigmees/flight.md")).document().getTextContent();
            require(flight.contains("Curios") == loaded("curios"), "Curios section visibility");
            if (loaded("anvilcraft")) {
                var transcendent = guide.getPage(PigmeeCraft.id("integrations/anvilcraft/transcendent-pigmee.md"))
                        .document().getTextContent();
                require(transcendent.contains("AnvilCraft: PigsPlus") == loaded("anvilcraft_pigsplus"),
                        "PigsPlus collision section visibility");
            }
            try (var search = new GuideSearch()) {
                search.index(guide);
                for (int work = 0; work < 100; work++) search.processWork();
                require(search.searchGuide("\"" + foundation + "\"", guide).stream()
                        .anyMatch(resultPage -> resultPage.pageId().equals(PigmeeCraft.id("getting-started.md"))),
                        "Iron foundation must be searchable");
                for (String other : List.of("LT Overload Crystal Block", "AE2 Fluix Block"))
                    require(search.searchGuide("\"" + other + "\"", guide).stream()
                            .noneMatch(resultPage -> resultPage.pageId().equals(PigmeeCraft.id("getting-started.md"))),
                            "Removed foundation must not be indexed: " + other);
                for (var integration : List.of(new String[] {"create", "integrations/create/running-wheel.md", "Running Wheel"},
                        new String[] {"ae2", "integrations/ae2/synthesis-station.md", "Synthesis Station"},
                        new String[] {"productivebees", "integrations/productive-bees/pig-bee.md", "Pig Bee"},
                        new String[] {"anvilcraft", "integrations/anvilcraft/transcendent-pigmee.md", "Transcendent Pigmee"})) {
                    boolean found = search.searchGuide("\"" + integration[2] + "\"", guide).stream()
                            .anyMatch(resultPage -> resultPage.pageId().equals(PigmeeCraft.id(integration[1])));
                    require(found == loaded(integration[0]), "Conditional search page: " + integration[1]);
                }
            }
        }

        var recipe = mc.getSingleplayerServer().overworld().recipeAccess().byKey(net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.RECIPE, PigmeeCraft.id("pigmee_guide"))).orElseThrow();
        var input = CraftingInput.of(2, 1, List.of(new ItemStack(Items.BOOK), new ItemStack(Items.DYE.pick(net.minecraft.world.item.DyeColor.PINK))));
        require(((net.minecraft.world.item.crafting.CraftingRecipe) recipe.value()).matches(input, mc.level), "Book recipe input");
        var result = ((net.minecraft.world.item.crafting.CraftingRecipe) recipe.value()).assemble(input);
        require(ItemStack.isSameItemSameComponents(result, PigmeeGuideIntegration.createGuideItem()), "Book guide ID component");
        require(result.getHoverName().getString().equals(language.equals("zh_cn") ? "猪咪工艺手册" : "Pigmee Craft Guide"), "Book title localization");
    }

    private static void optionalPage(Guide guide, String modId, String page, String item) {
        require(guide.pageExists(PigmeeCraft.id(page)) == loaded(modId), "Optional page availability: " + page);
        var anchor = guide.getIndex(ItemIndex.class).get(PigmeeCraft.id(item));
        require((anchor != null) == loaded(modId), "Optional item index: " + item);
        if (anchor != null) require(anchor.pageId().equals(PigmeeCraft.id(page)), "Wrong item page: " + item);
        if (loaded(modId) && !page.startsWith("hidden/")) require(guide.getParsedPage(PigmeeCraft.id(page))
                .getFrontmatter().navigationEntry().parent().equals(PigmeeCraft.id(page.substring(0, page.lastIndexOf('/') + 1) + "index.md")),
                "Integration page must belong to its mod directory: " + page);
    }

    private static boolean loaded(String modId) { return ModList.get().isLoaded(modId); }

    private static void open(Minecraft mc, String page) {
        GuidesCommon.openGuide(mc.player, PigmeeCraft.id("guide"), new PageAnchor(PigmeeCraft.id(page), null));
    }

    private static void language(Minecraft mc, String language) {
        mc.gui.setScreen(null);
        mc.getLanguageManager().setSelected(language);
        mc.options.languageCode = language;
        reloading = true;
        mc.reloadResourcePacks().whenComplete((ignored, failure) -> {
            reloadFailure = failure;
            reloading = false;
        });
    }

    private static void screenshot(Minecraft mc, String name) {
        Screenshot.grab(mc.gameDirectory, "pigmee-guide-" + name + ".png", mc.gameRenderer.mainRenderTarget(), 1, ignored -> {});
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void report(Minecraft mc, String message) {
        System.out.println("PIGMEE_GUIDE_CLIENT_PROBE " + message);
        try { Files.writeString(mc.gameDirectory.toPath().resolve("pigmee-guide-result.txt"), message); }
        catch (Exception failure) { throw new RuntimeException(failure); }
    }
}
