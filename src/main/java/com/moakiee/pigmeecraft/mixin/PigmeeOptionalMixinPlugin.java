package com.moakiee.pigmeecraft.mixin;

import java.util.List;
import java.util.Set;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Gates optional mod mixin configs on Forge 1.20.1 before Mixin resolves optional target classes. */
public final class PigmeeOptionalMixinPlugin implements IMixinConfigPlugin {
    private String mixinPackage = "";

    @Override
    public void onLoad(String mixinPackage) {
        this.mixinPackage = mixinPackage == null ? "" : mixinPackage;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinPackage.equals("com.moakiee.pigmeecraft.mixin.ae2")) {
            return loaded("ae2");
        }
        if (mixinPackage.equals("com.moakiee.pigmeecraft.mixin.anvilcraft")) {
            return loaded("anvilcraft");
        }
        if (mixinPackage.equals("com.moakiee.pigmeecraft.mixin.cataclysm")) {
            return loaded("cataclysm");
        }
        if (mixinPackage.equals("com.moakiee.pigmeecraft.mixin.ipn")) {
            return loaded("ae2") && loaded("inventoryprofilesnext");
        }
        if (mixinPackage.equals("com.moakiee.pigmeecraft.mixin.lt")) {
            return loaded("ae2") && loaded("ae2lt");
        }
        if (mixinPackage.equals("com.moakiee.pigmeecraft.mixin.workstation")
                && mixinClassName.endsWith("PigmeeRenderOriginMixin")) {
            return !loaded("sodium") && !loaded("embeddium");
        }
        return true;
    }

    private static boolean loaded(String id) {
        LoadingModList list = LoadingModList.get();
        return list != null && list.getMods().stream().anyMatch(mod -> mod.getModId().equals(id));
    }

    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String name, ClassNode node, String mixin, IMixinInfo info) {}
}
