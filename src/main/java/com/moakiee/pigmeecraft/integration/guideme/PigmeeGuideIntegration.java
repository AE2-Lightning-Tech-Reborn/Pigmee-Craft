package com.moakiee.pigmeecraft.integration.guideme;

import com.moakiee.pigmeecraft.PigmeeCraft;
import guideme.Guide;
import guideme.GuideItemSettings;
import guideme.Guides;
import guideme.color.ConstantColor;
import guideme.color.SymbolicColorResolver;
import guideme.compiler.IndexingContext;
import guideme.compiler.IndexingSink;
import guideme.compiler.TagCompiler;
import guideme.compiler.tags.OptionalSectionCompiler;
import guideme.libs.mdast.mdx.model.MdxJsxElementFields;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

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

    /**
     * GuideME 21.1.22 hides sections at render time but otherwise indexes their inactive text.
     * Also supports comma-separated AND conditions such as {@code modId="ae2,ae2lt"}.
     */
    private static final class SearchableOptionalSection extends OptionalSectionCompiler {
        @Override
        protected void compile(guideme.compiler.PageCompiler compiler,
                guideme.document.block.LytBlockContainer parent,
                MdxJsxElementFields el) {
            var modId = guideme.compiler.tags.MdxAttrs.getString(compiler, parent, el, MOD_ID_ATTR, null);
            if (modId == null) {
                parent.appendError(compiler, "Missing modId attribute.", el);
                return;
            }
            if (matchesAll(modId)) {
                compiler.compileBlockContext(el.children(), parent);
            }
        }

        @Override
        public void index(IndexingContext indexer, MdxJsxElementFields element, IndexingSink sink) {
            var modId = element.getAttributeString(MOD_ID_ATTR, null);
            if (modId != null && matchesAll(modId)) indexer.indexContent(element.children(), sink);
        }

        private static boolean matchesAll(String expr) {
            for (String branch : expr.split("\\|")) {
                boolean branchMatched = true;
                for (String part : branch.split(",")) {
                    String trimmed = part.trim();
                    if (!trimmed.isEmpty() && !test(trimmed)) {
                        branchMatched = false;
                        break;
                    }
                }
                if (branchMatched) return true;
            }
            return false;
        }
    }
}
