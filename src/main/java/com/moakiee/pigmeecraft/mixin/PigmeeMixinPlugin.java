package com.moakiee.pigmeecraft.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Select integrations before Mixin attempts to resolve optional target classes. */
public final class PigmeeMixinPlugin implements IMixinConfigPlugin {
    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.endsWith("AnvilSmithingMenuMixin")) return loaded("anvilcraft");
        if (mixinClassName.endsWith("LightningBoltRendererMixin")) return loaded("ae2") && loaded("ae2lt");
        if (mixinClassName.endsWith("BigMentalmathSlotMixin")) return loaded("ae2") && loaded("ae2lt");
        if (mixinClassName.endsWith("PigmeeRecipeTransferStorageMixin")) return loaded("ae2");
        if (mixinClassName.endsWith("PigmeeStationPowerSourceMixin")) return loaded("ae2");
        if (mixinClassName.endsWith("PigmeeMenuTypeBuilderAccessor")) return loaded("ae2");
        if (mixinClassName.endsWith("AdvancedPigmeeCellTypeLimitMixin")) return loaded("ae2");
        if (mixinClassName.endsWith("PigmeeCellDisassemblyMixin")) return loaded("ae2");
        if (mixinClassName.endsWith("IpnContainerClickerMixin"))
            return loaded("ae2") && loaded("inventoryprofilesnext");
        if (mixinClassName.endsWith("PigmeeRenderOriginMixin"))
            return !loaded("sodium") && !loaded("embeddium");
        return true;
    }
    private static boolean loaded(String id) {
        return LoadingModList.get().getMods().stream().anyMatch(mod -> mod.getModId().equals(id));
    }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
