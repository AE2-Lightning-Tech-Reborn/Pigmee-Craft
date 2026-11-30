package com.moakiee.pigmeecraft.menu;

import appeng.menu.me.items.CraftingTermMenu;
import appeng.helpers.IMenuCraftingPacket;
import java.util.List;
import appeng.menu.implementations.MenuTypeBuilder;
import com.moakiee.pigmeecraft.integration.ae2.PigmeeMenuTypeBuilder;
import com.moakiee.pigmeecraft.blockentity.PigmeeSynthesisStationBlockEntity;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.MenuType;

/** AE2 crafting-terminal menu backed by a Pigmee station's combined adjacent storage. */
public final class PigmeeSynthesisStationMenu extends CraftingTermMenu {
    public static final MenuType<PigmeeSynthesisStationMenu> TYPE = PigmeeMenuTypeBuilder.build(
            MenuTypeBuilder.create(PigmeeSynthesisStationMenu::new, PigmeeSynthesisStationBlockEntity.class)
                    .withMenuTitle(host -> Component.translatable("block.pigmeecraft.pigmee_synthesis_station")),
            new ResourceLocation(com.moakiee.pigmeecraft.PigmeeCraft.MODID, "pigmee_synthesis_station"));

    @Override
    protected boolean showsCraftables() {
        return false;
    }

    @Override
    public void startAutoCrafting(List<IMenuCraftingPacket.AutoCraftEntry> toCraft) {
        // This standalone station has no ME crafting service.
    }

    public PigmeeSynthesisStationMenu(
            int id,
            Inventory playerInventory,
            PigmeeSynthesisStationBlockEntity host) {
        super(TYPE, id, playerInventory, host, true);
    }
}
