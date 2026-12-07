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
import guideme.compiler.tags.BlockTagCompiler;
import guideme.compiler.tags.MdxAttrs;
import guideme.document.block.LytBlockContainer;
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

    /** Uses the same mod conditions for block rendering and full-text indexing. */
    private static final class SearchableOptionalSection extends BlockTagCompiler {
        private static final String MOD_ID_ATTR = "modId";

        @Override
        public Set<String> getTagNames() {
            return Set.of("OptionalSection");
        }

        @Override
        protected void compile(PageCompiler compiler, LytBlockContainer parent, MdxJsxElementFields element) {
            String expression = MdxAttrs.getString(compiler, parent, element, MOD_ID_ATTR, null);
            if (expression == null) {
                parent.appendError(compiler, "Missing modId attribute.", element);
                return;
            }
            if (matches(expression)) {
                compiler.compileBlockContext(element.children(), parent);
            }
        }

        @Override
        public void index(IndexingContext indexer, MdxJsxElementFields element, IndexingSink sink) {
            String expression = element.getAttributeString(MOD_ID_ATTR, null);
            if (expression != null && matches(expression)) indexer.indexContent(element.children(), sink);
        }

        private static boolean matches(String expression) {
            for (String alternative : expression.split("\\|", -1)) {
                boolean matchesAll = true;
                for (String term : alternative.split(",", -1)) {
                    if (!test(term.trim())) {
                        matchesAll = false;
                        break;
                    }
                }
                if (matchesAll) return true;
            }
            return false;
        }

        private static boolean test(String modId) {
            boolean absent = modId.startsWith("!");
            String id = absent ? modId.substring(1) : modId;
            return !id.isEmpty() && ModList.get().isLoaded(id) != absent;
        }
    }
}
