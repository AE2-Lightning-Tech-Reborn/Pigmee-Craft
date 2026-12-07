package com.moakiee.pigmeecraft.client;

import com.moakiee.pigmeecraft.item.ResearchNoteItem;
import com.moakiee.pigmeecraft.logic.research.ResearchNoteData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.BookViewScreen;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.WrittenBookItem;

public final class ResearchNoteScreen {
    private ResearchNoteScreen() {
    }

    public static void open(ItemStack book) {
        if (book.getItem() instanceof ResearchNoteItem && ResearchNoteData.read(book) != null
                && WrittenBookItem.makeSureTagIsValid(book.getTag())) {
            Minecraft.getInstance().setScreen(new BookViewScreen(new BookViewScreen.WrittenBookAccess(book)));
        }
    }
}
