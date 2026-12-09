package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.item.ItemStack;

public final class PigmeeStackData {
    static final int MAX_FEEDINGS = 3;
    private static final String EMBER_MODE = "pigmeecraft:ember_mode";
    private static final String FEEDINGS = "pigmeecraft:feedings";
    private static final String TEMPLATE = "pigmeecraft:smithing_template";
    private static final String PROJECTILE_ITEM = "pigmeecraft:projectile_item";

    public static boolean is(ItemStack stack, Variant variant) {
        return stack.getItem() instanceof AnvilPigmeeItem pigmee && pigmee.variant() == variant;
    }

    public static boolean ember(ItemStack stack) {
        return is(stack, Variant.EMBER) || is(stack, Variant.TRANSCENDENT) && stack.hasTag() && stack.getTag().getBoolean(EMBER_MODE);
    }

    public static boolean frost(ItemStack stack) {
        return is(stack, Variant.FROST) || is(stack, Variant.TRANSCENDENT) && !ember(stack);
    }

    public static void toggleMode(ItemStack stack) {
        boolean ember = ember(stack);
        if (ember) stack.removeTagKey(EMBER_MODE);
        else stack.getOrCreateTag().putBoolean(EMBER_MODE, true);
    }

    static MutableComponent modeName(ItemStack stack) {
        return Component.translatable(ember(stack)
                ? "tooltip.pigmeecraft.pigmee_ember_mode" : "tooltip.pigmeecraft.pigmee_frost_mode");
    }

    static int feedings(ItemStack stack) {
        return stack.hasTag() ? Mth.clamp(stack.getTag().getInt(FEEDINGS), 0, MAX_FEEDINGS) : 0;
    }

    public static ItemStack feed(ItemStack stack) {
        ItemStack result = stack.copyWithCount(1);
        int feedings = Math.min(MAX_FEEDINGS, feedings(stack) + 1);
        result.getOrCreateTag().putInt(FEEDINGS, feedings);
        return result;
    }

    public static int consumptionPercent(ItemStack stack) {
        return Math.max(0, 50 - 20 * feedings(stack));
    }

    public static void setTemplate(ItemStack stack, ItemStack template) {
        String id = BuiltInRegistries.ITEM.getKey(template.getItem()).toString();
        stack.getOrCreateTag().putString(TEMPLATE, id);
    }

    public static ItemStack template(ItemStack stack) {
        String name = stack.hasTag() ? stack.getTag().getString(TEMPLATE) : "";
        var id = name.isEmpty() ? null : ResourceLocation.tryParse(name);
        return id == null ? ItemStack.EMPTY : lookupItem(id);
    }

    public static void storeProjectile(FallingBlockEntity projectile, ItemStack stack) {
        projectile.getPersistentData().put(PROJECTILE_ITEM, stack.copyWithCount(1).save(new CompoundTag()));
    }

    public static ItemStack recoverProjectile(FallingBlockEntity projectile) {
        var data = projectile.getPersistentData();
        if (!data.contains(PROJECTILE_ITEM)) return ItemStack.EMPTY;
        return ItemStack.of(data.getCompound(PROJECTILE_ITEM));
    }

    static ItemStack anvilItem(String path) {
        return lookupItem(new ResourceLocation("anvilcraft", path));
    }

    private static ItemStack lookupItem(ResourceLocation id) {
        return BuiltInRegistries.ITEM.getOptional(id).map(item -> item.getDefaultInstance()).orElse(ItemStack.EMPTY);
    }

}
