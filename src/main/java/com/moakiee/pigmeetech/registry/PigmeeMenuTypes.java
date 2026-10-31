package com.moakiee.pigmeetech.registry;

import com.moakiee.pigmeetech.menu.PigmeeMolecularAssemblerMenu;
import com.moakiee.pigmeetech.menu.PigmeePatternProviderMenu;
import com.moakiee.pigmeetech.menu.PigmeeSynthesisStationMenu;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class PigmeeMenuTypes {
    public static final DeferredRegister<MenuType<?>> MENU_TYPES =
            DeferredRegister.create(Registries.MENU, com.moakiee.pigmeetech.PigmeeTech.MODID);

    public static final DeferredHolder<MenuType<?>, MenuType<com.moakiee.pigmeetech.menu.PigmeeBankMenu>>
            PIGMEE_BANK = MENU_TYPES.register("pigmee_bank", () -> com.moakiee.pigmeetech.menu.PigmeeBankMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<com.moakiee.pigmeetech.menu.PigmeeBankMenu>>
            PIGMEE_TANK = MENU_TYPES.register("pigmee_tank", () -> com.moakiee.pigmeetech.menu.PigmeeBankMenu.TANK_TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PigmeePatternProviderMenu>>
            PIGMEE_PATTERN_PROVIDER =
                    MENU_TYPES.register(
                            "pigmee_pattern_provider", () -> PigmeePatternProviderMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PigmeeMolecularAssemblerMenu>>
            PIGMEE_MOLECULAR_ASSEMBLER =
                    MENU_TYPES.register(
                            "pigmee_molecular_assembler", () -> PigmeeMolecularAssemblerMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PigmeeSynthesisStationMenu>>
            PIGMEE_SYNTHESIS_STATION =
                    MENU_TYPES.register(
                            "pigmee_synthesis_station", () -> PigmeeSynthesisStationMenu.TYPE);
}
