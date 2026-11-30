package com.moakiee.pigmeecraft.integration.ae2;

import com.moakiee.pigmeecraft.registry.*;

import com.moakiee.pigmeecraft.menu.PigmeeMolecularAssemblerMenu;
import com.moakiee.pigmeecraft.menu.PigmeePatternProviderMenu;
import com.moakiee.pigmeecraft.menu.PigmeeSynthesisStationMenu;

import net.minecraft.world.inventory.MenuType;
import net.minecraftforge.registries.RegistryObject;

public final class Ae2MenuTypes {
    public static final RegistryObject< MenuType<PigmeePatternProviderMenu>>
            PIGMEE_PATTERN_PROVIDER =
                    PigmeeMenuTypes.MENU_TYPES.register(
                            "pigmee_pattern_provider", () -> PigmeePatternProviderMenu.TYPE);

    public static final RegistryObject< MenuType<PigmeeMolecularAssemblerMenu>>
            PIGMEE_MOLECULAR_ASSEMBLER =
                    PigmeeMenuTypes.MENU_TYPES.register(
                            "pigmee_molecular_assembler", () -> PigmeeMolecularAssemblerMenu.TYPE);

    public static final RegistryObject< MenuType<PigmeeSynthesisStationMenu>>
            PIGMEE_SYNTHESIS_STATION =
                    PigmeeMenuTypes.MENU_TYPES.register(
                            "pigmee_synthesis_station", () -> PigmeeSynthesisStationMenu.TYPE);
}
