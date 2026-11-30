package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.mixin.integration.ae2.PigmeeMenuTypeBuilderAccessor;
import appeng.menu.AEBaseMenu;
import appeng.menu.MenuOpener;
import appeng.menu.implementations.MenuTypeBuilder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.common.extensions.IForgeMenuType;

public final class PigmeeMenuTypeBuilder {
    private PigmeeMenuTypeBuilder() {
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static <M extends AEBaseMenu, I> MenuType<M> build(
            MenuTypeBuilder<M, I> builder, ResourceLocation id) {
        var accessor = (PigmeeMenuTypeBuilderAccessor<M, I>) (Object) builder;
        if (accessor.pigmeecraft$getMenuType() != null) {
            throw new IllegalStateException("Menu type builder was already used: " + id);
        }
        accessor.pigmeecraft$setId(id);
        var menuType = IForgeMenuType.create(accessor::pigmeecraft$fromNetwork);
        accessor.pigmeecraft$setMenuType(menuType);
        MenuOpener.addOpener(menuType,
                (player, locator, fromSubMenu) -> accessor.pigmeecraft$open(player, locator, fromSubMenu));
        return menuType;
    }
}
