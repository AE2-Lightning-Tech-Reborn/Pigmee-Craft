package com.moakiee.pigmeecraft.debug;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.integration.guideme.PigmeeGuideIntegration;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import guideme.Guides;
import guideme.color.SymbolicColor;
import guideme.document.block.LytVisitor;
import guideme.document.flow.LytFlowContent;
import guideme.indices.ItemIndex;
import guideme.internal.search.GuideSearch;
import guideme.ui.GuideUiHost;
import java.nio.file.Files;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class PigmeeGuideClientProbe {
    private static int phase;
    private static int ticks;
    private static boolean opening;
    private static boolean done;
    private static String nextLanguage;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done || !Boolean.getBoolean("pigmeecraft.guideClientProbe")) return;
        var minecraft = Minecraft.getInstance();
        minecraft.options.pauseOnLostFocus = false;
        try {
            require(++ticks < 2400, "Guide probe timed out");
            if (!opening && minecraft.screen instanceof TitleScreen) {
                opening = true;
                minecraft.options.renderDistance().set(4);
                PigmeeClientTestWorld.open(minecraft, "PigmeeGuideForgeReview");
                return;
            }
            if (minecraft.level == null || minecraft.player == null || minecraft.getOverlay() != null) return;
            if (phase == 0) {
                String language = minecraft.getLanguageManager().getSelected();
                nextLanguage = language.equals("zh_cn") ? "en_us" : "zh_cn";
                validate(language.equals("zh_cn") ? "zh_cn" : "en_us");
                var guide = PigmeeGuideIntegration.createGuideItem();
                minecraft.player.setItemInHand(InteractionHand.MAIN_HAND, guide);
                guide.use(minecraft.level, minecraft.player, InteractionHand.MAIN_HAND);
                require(minecraft.screen instanceof GuideUiHost host
                        && host.getGuide() == Guides.getById(PigmeeCraft.id("guide")), "Guide item opens the Pigmee guide");
                minecraft.setScreen(null);
                minecraft.getLanguageManager().setSelected(nextLanguage);
                minecraft.options.languageCode = nextLanguage;
                phase = 1;
                minecraft.reloadResourcePacks().whenComplete((unused, failure) -> minecraft.execute(() -> {
                    if (failure != null) finish(minecraft, "FAIL: resource reload: " + failure);
                    else phase = 2;
                }));
            } else if (phase == 2) {
                int pages = validate(nextLanguage);
                finish(minecraft, "PASS: initial load, guide item, en_us/zh_cn, optional pages, item index, search; pages=" + pages);
            }
        } catch (Throwable failure) {
            failure.printStackTrace();
            finish(minecraft, "FAIL: " + failure);
        }
    }

    private static int validate(String language) throws Exception {
        var guide = Guides.getById(PigmeeCraft.id("guide"));
        require(guide != null && guide.pageExists(PigmeeCraft.id("index.md")), "Guide pages loaded on first reload");
        var mods = ModList.get();
        var integrations = Map.of("ae2", PigmeeCompat.hasAe2(), "lightning-tech", PigmeeCompat.hasLightningTech(),
                "create", PigmeeCompat.hasCreate(), "productive-bees", mods.isLoaded("productivebees"),
                "curios", mods.isLoaded("curios"), "anvilcraft", mods.isLoaded("anvilcraft"));
        boolean anyIntegration = integrations.containsValue(true);
        require(guide.pageExists(PigmeeCraft.id("integrations/index.md")) == anyIntegration, "Integration root visibility");
        for (var integration : integrations.entrySet()) {
            require(guide.pageExists(PigmeeCraft.id("integrations/" + integration.getKey() + "/index.md")) == integration.getValue(),
                    "Integration directory visibility: " + integration.getKey());
        }
        for (var page : guide.getPages()) {
            require(page.getLanguage().equals(language), "Missing translation: " + page.getId());
            var navigation = page.getFrontmatter().navigationEntry();
            if (navigation != null && navigation.parent() != null) {
                require(guide.pageExists(navigation.parent()), "Missing navigation parent: " + page.getId());
            }
            var compiled = guide.getPage(page.getId());
            require(compiled != null, "Missing compiled page: " + page.getId());
            compiled.document().visit(new LytVisitor() {
                @Override
                public Result beforeFlowContent(LytFlowContent content) {
                    require(content.getStyle().color() != SymbolicColor.ERROR_TEXT,
                            "Page compilation error: " + page.getId() + " / " + compiled.document().getTextContent());
                    return Result.CONTINUE;
                }
            });
        }
        var biPage = PigmeeCraft.id("integrations/lightning-tech/big-mentalmath.md");
        var bi = guide.getIndex(ItemIndex.class).get(PigmeeCraft.id("big_pigmee_mentalmath_unit"));
        boolean supported = PigmeeCompat.hasExactCpu();
        require(guide.pageExists(biPage) == supported && (bi != null) == supported
                && (!supported || bi.pageId().equals(biPage)), "BI guide visibility and item index");
        var rainbowPage = PigmeeCraft.id("pigmees/rainbow.md");
        validateFlyingPigmeeModels();
        var itemIndex = guide.getIndex(ItemIndex.class);
        for (String item : java.util.List.of("pigmee_world", "world_pigmee_fumo")) {
            var anchor = itemIndex.get(PigmeeCraft.id(item));
            require(anchor != null && anchor.pageId().equals(PigmeeCraft.id("pigmees/world.md")), "World guide link " + item);
        }
        var transcendent = itemIndex.get(PigmeeCraft.id("transcendent_pigmee_fumo"));
        require((transcendent != null) == mods.isLoaded("anvilcraft"), "Transcendent Pigmee item index");
        if (transcendent != null) {
            require(transcendent.pageId().equals(PigmeeCraft.id("integrations/anvilcraft/transcendent-pigmee.md")),
                    "Transcendent Pigmee guide link");
            var minecraft = Minecraft.getInstance();
            for (var variant : AnvilPigmees.Variant.values()) {
                require(minecraft.getItemRenderer().getItemModelShaper().getItemModel(AnvilPigmees.item(variant).getDefaultInstance())
                        != minecraft.getModelManager().getMissingModel(), "Missing Pigmee item model: " + variant);
                require(minecraft.getBlockRenderer().getBlockModel(AnvilPigmees.block(variant).defaultBlockState())
                        != minecraft.getModelManager().getMissingModel(), "Missing Pigmee block model: " + variant);
            }
        }
        require(itemIndex.get(PigmeeCraft.id("rainbow_pigmee_fumo")).pageId().equals(rainbowPage), "Rainbow Pigmee item index");
        var journal = itemIndex.get(PigmeeCraft.id("hyperdimensional_pigmee_fumo"));
        require((journal != null) == PigmeeCompat.hasLightningTech(), "Hyperdimensional Pigmee item index");
        if (journal != null) {
            require(journal.pageId().equals(PigmeeCraft.id("hidden/hyperdimensional-pigmee.md")), "Hidden journal item index");
        }
        if (language.equals("en_us")) {
            String phrase = "overloaded cables";
            String rendered = guide.getPage(rainbowPage).document().getTextContent();
            require(rendered.contains(phrase) == PigmeeCompat.hasLightningTech(), "Conditional block text visibility");
            try (var search = new GuideSearch()) {
                search.index(guide);
                for (int i = 0; i < 100; i++) search.processWork();
                require(search.searchGuide("\"" + phrase + "\"", guide).stream().anyMatch(result -> result.pageId().equals(rainbowPage))
                        == PigmeeCompat.hasLightningTech(), "Conditional text search visibility");
            }
        }
        return guide.getPages().size();
    }

    private static void validateFlyingPigmeeModels() {
        var minecraft = Minecraft.getInstance();
        for (var state : PigmeeFumos.FLYING_PIGMEE_FUMO.get().getStateDefinition().getPossibleStates()) {
            var model = minecraft.getBlockRenderer().getBlockModel(state);
            var random = RandomSource.create(42);
            require(model != minecraft.getModelManager().getMissingModel(), "Missing Flying Pigmee block model");
            require(model.getQuads(state, null, random).isEmpty(), "Flying Pigmee preview has static geometry");
            for (var direction : Direction.values()) {
                require(model.getQuads(state, direction, random).isEmpty(), "Flying Pigmee preview has static faces");
            }
            require(model.getParticleIcon().contents().name().equals(PigmeeCraft.id("block/pigmee_fumo")),
                    "Flying Pigmee block particles");
        }
        var stack = PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get().getDefaultInstance();
        require(minecraft.getItemRenderer().getItemModelShaper().getItemModel(stack).isCustomRenderer(),
                "Flying Pigmee item uses its animated renderer");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void finish(Minecraft minecraft, String result) {
        done = true;
        try {
            Files.writeString(minecraft.gameDirectory.toPath().resolve("pigmee-guide-result.txt"), result);
        } catch (Exception failure) {
            throw new IllegalStateException("Could not write guide probe result", failure);
        } finally {
            minecraft.stop();
        }
    }
}
