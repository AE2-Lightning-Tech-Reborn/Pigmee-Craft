package com.moakiee.pigmeecraft.firework;

import it.unimi.dsi.fastutil.ints.IntList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.FireworkExplosion;

public final class PigmeeFireworks {
    private PigmeeFireworks() {}

    public static FireworkExplosion.Shape shape() {
        return FireworkExplosion.Shape.valueOf("PIGMEECRAFT_PIGMEE");
    }

    public static ItemStack displayStar() {
        var star = new ItemStack(Items.FIREWORK_STAR);
        star.set(DataComponents.FIREWORK_EXPLOSION, new FireworkExplosion(shape(),
                IntList.of(DyeColor.PINK.getFireworkColor()), IntList.of(), false, false));
        return star;
    }
}
