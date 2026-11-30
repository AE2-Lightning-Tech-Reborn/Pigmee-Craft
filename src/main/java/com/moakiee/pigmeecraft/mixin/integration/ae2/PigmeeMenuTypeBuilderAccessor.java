package com.moakiee.pigmeecraft.mixin.integration.ae2;

import appeng.menu.AEBaseMenu;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.locator.MenuLocator;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MenuType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = MenuTypeBuilder.class, remap = false)
public interface PigmeeMenuTypeBuilderAccessor<M extends AEBaseMenu, I> {
    @Accessor("id")
    void pigmeecraft$setId(ResourceLocation id);

    @Accessor("menuType")
    MenuType<M> pigmeecraft$getMenuType();

    @Accessor("menuType")
    void pigmeecraft$setMenuType(MenuType<M> menuType);

    @Invoker("fromNetwork")
    M pigmeecraft$fromNetwork(int containerId, Inventory inventory, FriendlyByteBuf data);

    @Invoker("open")
    boolean pigmeecraft$open(Player player, MenuLocator locator, boolean fromSubMenu);
}
