package com.moakiee.pigmeecraft.client.provider;

import appeng.client.gui.AEBaseScreen;
import appeng.client.gui.style.ScreenStyle;
import com.moakiee.pigmeecraft.menu.PigmeePatternProviderMenu;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class PigmeePatternProviderScreen extends AEBaseScreen<PigmeePatternProviderMenu> {
    public PigmeePatternProviderScreen(
            PigmeePatternProviderMenu menu,
            Inventory playerInventory,
            Component title,
            ScreenStyle style) {
        super(menu, playerInventory, title, style);
    }

    @Override
    protected boolean shouldAddToolbar() {
        return false;
    }
}
