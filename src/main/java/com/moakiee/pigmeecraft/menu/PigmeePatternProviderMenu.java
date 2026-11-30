package com.moakiee.pigmeecraft.menu;

import appeng.menu.AEBaseMenu;
import appeng.menu.SlotSemantics;
import appeng.menu.implementations.MenuTypeBuilder;
import appeng.menu.slot.AppEngSlot;
import appeng.menu.slot.RestrictedInputSlot;
import appeng.api.crafting.PatternDetailsHelper;
import com.moakiee.pigmeecraft.integration.ae2.PigmeeMenuTypeBuilder;
import com.moakiee.pigmeecraft.blockentity.PigmeePatternProviderBlockEntity;
import com.moakiee.pigmeecraft.logic.provider.PigmeePatternProviderReturnInventory;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class PigmeePatternProviderMenu extends AEBaseMenu {
    public static final MenuType<PigmeePatternProviderMenu> TYPE = PigmeeMenuTypeBuilder.build(
            MenuTypeBuilder.create(PigmeePatternProviderMenu::new, PigmeePatternProviderBlockEntity.class)
                    .withMenuTitle(host -> Component.translatable("block.pigmeecraft.pigmee_pattern_provider")),
            new ResourceLocation(com.moakiee.pigmeecraft.PigmeeCraft.MODID, "pigmee_pattern_provider"));

    private static final int PATTERN_X = 62;
    private static final int PATTERN_Y = 49;
    private static final int RETURN_X = 8;
    private static final int RETURN_Y = 113;
    private static final int PLAYER_X = 8;
    private static final int PLAYER_Y = 147;
    private static final int HOTBAR_Y = 205;
    private static final int SLOT_SPACING = 18;

    public PigmeePatternProviderMenu(
            int id,
            Inventory playerInventory,
            PigmeePatternProviderBlockEntity host) {
        super(TYPE, id, playerInventory, host);

        var patternInventory = host.getPatternInventory().toContainer();
        for (int slot = 0; slot < PigmeePatternProviderBlockEntity.PATTERN_SLOT_COUNT; slot++) {
            var patternSlot = new Slot(patternInventory, slot, PATTERN_X + slot * SLOT_SPACING, PATTERN_Y) {
                @Override
                public boolean mayPlace(ItemStack stack) {
                    return PatternDetailsHelper.isEncodedPattern(stack);
                }
            };
            addSlot(patternSlot, SlotSemantics.ENCODED_PATTERN);
        }

        var returnMenuInventory = host.getReturnInventory().createMenuWrapper().toContainer();
        for (int slot = 0; slot < PigmeePatternProviderReturnInventory.SLOT_COUNT; slot++) {
            var returnSlot = new Slot(returnMenuInventory, slot, RETURN_X + slot * SLOT_SPACING, RETURN_Y);
            addSlot(returnSlot, SlotSemantics.STORAGE);
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                int inventorySlot = column + row * 9 + 9;
                addSlot(
                        new Slot(
                                playerInventory,
                                inventorySlot,
                                PLAYER_X + column * SLOT_SPACING,
                                PLAYER_Y + row * SLOT_SPACING),
                        SlotSemantics.PLAYER_INVENTORY);
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(
                    new Slot(
                            playerInventory,
                            column,
                            PLAYER_X + column * SLOT_SPACING,
                            HOTBAR_Y),
                    SlotSemantics.PLAYER_HOTBAR);
        }
    }

}
