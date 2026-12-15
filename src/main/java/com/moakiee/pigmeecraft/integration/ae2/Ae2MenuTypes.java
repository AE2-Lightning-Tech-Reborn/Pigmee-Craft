package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.integration.PigmeeCompat;
import com.moakiee.pigmeecraft.menu.BigMentalmathMenu;
import com.moakiee.pigmeecraft.menu.PigmeeMolecularAssemblerMenu;
import com.moakiee.pigmeecraft.menu.PigmeePatternProviderMenu;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;
import com.moakiee.pigmeecraft.registry.*;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.neoforge.registries.DeferredHolder;

public final class Ae2MenuTypes {
    public static final DeferredHolder<MenuType<?>, MenuType<BigMentalmathMenu>> BIG_MENTALMATH =
            PigmeeCompat.hasExactCpu() ? PigmeeMenuTypes.MENU_TYPES.register(
                    "big_pigmee_mentalmath_unit", () -> BigMentalmathMenu.TYPE) : null;

    public static final DeferredHolder<MenuType<?>, MenuType<PigmeePatternProviderMenu>>
            PIGMEE_PATTERN_PROVIDER =
                    PigmeeMenuTypes.MENU_TYPES.register(
                            "pigmee_pattern_provider", () -> PigmeePatternProviderMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PigmeeMolecularAssemblerMenu>>
            PIGMEE_MOLECULAR_ASSEMBLER =
                    PigmeeMenuTypes.MENU_TYPES.register(
                            "pigmee_molecular_assembler", () -> PigmeeMolecularAssemblerMenu.TYPE);

    public static final DeferredHolder<MenuType<?>, MenuType<PigmeeSynthesisStationMenu>>
            PIGMEE_SYNTHESIS_STATION =
                    PigmeeMenuTypes.MENU_TYPES.register(
                            "pigmee_synthesis_station", () -> PigmeeSynthesisStationMenu.TYPE);
}
