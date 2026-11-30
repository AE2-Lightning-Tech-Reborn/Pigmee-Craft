package com.moakiee.pigmeecraft.integration.guideme;

import com.moakiee.pigmeecraft.PigmeeCraft;
import guideme.Guide;
import guideme.GuideItemSettings;
import guideme.Guides;
import guideme.color.ConstantColor;
import guideme.color.SymbolicColorResolver;
import guideme.compiler.IndexingContext;
import guideme.compiler.IndexingSink;
import guideme.compiler.PageCompiler;
import guideme.compiler.TagCompiler;
import guideme.compiler.tags.FlowTagCompiler;
import guideme.document.flow.LytFlowParent;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** Loaded only when GuideME is available. */
public final class PigmeeGuideIntegration {
    private PigmeeGuideIntegration() {}

    public static void registerClientGuide() {
        Guide.builder(PigmeeCraft.id("guide"))
                .itemSettings(new GuideItemSettings(
                        Optional.of(Component.translatable("pigmeecraft.guide.title")),
                        List.of(Component.translatable("pigmeecraft.guide.tooltip")), Optional.empty()))
                .extension(SymbolicColorResolver.EXTENSION_POINT, id ->
                        id.equals(PigmeeCraft.id("accent")) ? new ConstantColor(0xFFF2AFCB, 0xFF9C345F) : null)
                .extension(TagCompiler.EXTENSION_POINT, new SearchableOptionalSection())
                .build();
    }

    public static ItemStack createGuideItem() {
        return Guides.createGuideItem(PigmeeCraft.id("guide"));
    }

    /** GuideME 21.1.22 hides sections at render time but otherwise indexes their inactive text. */
    private static final class SearchableOptionalSection extends FlowTagCompiler {
        private static final String MOD_ID_ATTR = "modId";

        @Override
        public Set<String> getTagNames() {
            return Set.of("OptionalSection");
        }

        @Override
        protected void compile(PageCompiler compiler, LytFlowParent parent, MdxJsxElementFields element) {
            if (test(element.getAttributeString(MOD_ID_ATTR, null))) {
                compiler.compileFlowContext(element.children(), parent);
            }
        }

        @Override
        public void index(IndexingContext indexer, MdxJsxElementFields element, IndexingSink sink) {
            var modId = element.getAttributeString(MOD_ID_ATTR, null);
            if (modId != null && test(modId)) indexer.indexContent(element.children(), sink);
        }

        private static boolean test(String modId) {
            if (modId == null || modId.isBlank()) return false;
            boolean absent = modId.startsWith("!");
            String id = absent ? modId.substring(1) : modId;
            return ModList.get().isLoaded(id) != absent;
        }
    }
}
