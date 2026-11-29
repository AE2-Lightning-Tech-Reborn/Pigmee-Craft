package com.moakiee.pigmeecraft.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(Registries.MENU, com.moakiee.pigmeecraft.PigmeeCraft.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<com.moakiee.pigmeecraft.menu.PigmeeBankMenu>>
            PIGMEE_BANK = MENU_TYPES.register("pigmee_bank", () -> com.moakiee.pigmeecraft.menu.PigmeeBankMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<com.moakiee.pigmeecraft.menu.PigmeeBankMenu>>
            PIGMEE_TANK = MENU_TYPES.register("pigmee_tank", () -> com.moakiee.pigmeecraft.menu.PigmeeBankMenu.TANK_TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<com.moakiee.pigmeecraft.menu.PigmeeDimensionMenu>>
            PIGMEE_DIMENSION = MENU_TYPES.register("pigmee_dimension",
                    () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(
                            com.moakiee.pigmeecraft.menu.PigmeeDimensionMenu::new));

}
