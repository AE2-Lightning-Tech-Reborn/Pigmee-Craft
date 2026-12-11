package com.moakiee.pigmeecraft.mixin.workstation;

import com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup;
import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Gates all workstation mixins on startup config and skips vanilla section-grid hooks on Sodium/Embeddium. */
public final class PigmeeWorkstationMixinPlugin implements IMixinConfigPlugin {
    private static final String RENDER_ORIGIN_MIXIN =
            "com.moakiee.pigmeecraft.mixin.workstation.client.PigmeeRenderOriginMixin";

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (!PigmeeWorkstationStartup.enabled()) {
            return false;
        }
        if (!RENDER_ORIGIN_MIXIN.equals(mixinClassName)) {
            return true;
        }
        var mods = LoadingModList.get();
        return mods.getModFileById("sodium") == null && mods.getModFileById("embeddium") == null;
    }

    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
