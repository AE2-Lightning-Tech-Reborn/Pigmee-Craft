package com.moakiee.pigmeecraft.firework;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.FireworkRocketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class PigmeeFireworks {
    private static final FireworkRocketItem.Shape PIGMEE_SHAPE =
            FireworkRocketItem.Shape.create("PIGMEECRAFT_PIGMEE", -1, "pigmeecraft:pigmee");

    private PigmeeFireworks() {}

    public static FireworkRocketItem.Shape shape() {
        return PIGMEE_SHAPE;
    }

    public static ItemStack displayStar() {
        var star = new ItemStack(Items.FIREWORK_STAR);
        var explosion = new CompoundTag();
        shape().save(explosion);
        explosion.putIntArray("Colors", new int[] {DyeColor.PINK.getFireworkColor()});
        explosion.putIntArray("FadeColors", new int[0]);
        explosion.putBoolean("Trail", false);
        explosion.putBoolean("Flicker", false);
        star.getOrCreateTag().put("Explosion", explosion);
        return star;
    }
}
