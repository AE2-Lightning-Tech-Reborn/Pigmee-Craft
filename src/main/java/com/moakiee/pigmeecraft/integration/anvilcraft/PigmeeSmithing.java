package com.moakiee.pigmeecraft.integration.anvilcraft;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees.Variant;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SmithingTemplateItem;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;

public final class PigmeeSmithing {
    private static final TagKey<Item> ANVIL_TEMPLATES = TagKey.create(Registries.ITEM,
            Identifier.fromNamespaceAndPath("anvilcraft", "templates"));
    private static final String ROYAL_UPGRADE = "royal_steel_upgrade_smithing_template";
    private static final List<String> DEFAULT_TRANSCENDENT_UPGRADES = List.of(
            ROYAL_UPGRADE, "ember_metal_upgrade_smithing_template", "frost_metal_upgrade_smithing_template");

    public static boolean bindTemplate(ItemStack pigmee, ItemStack template, Level level) {
        if (template.isEmpty() || template.getItem() instanceof AnvilPigmeeItem) return false;
        boolean supported = template.getItem() instanceof SmithingTemplateItem || template.is(ANVIL_TEMPLATES)
                || level instanceof ServerLevel && ((ServerLevel) level).recipeAccess().recipeMap().byType(RecipeType.SMITHING).stream()
                        .anyMatch(holder -> holder.value().templateIngredient().filter(ingredient -> ingredient.test(template)).isPresent());
        if (supported) PigmeeStackData.setTemplate(pigmee, template);
        return supported;
    }

    public static boolean matchesUpgradeTemplate(ItemStack stack, Predicate<ItemStack> matches) {
        if (PigmeeStackData.is(stack, Variant.ROYAL)) {
            ItemStack royalTemplate = PigmeeStackData.anvilItem(ROYAL_UPGRADE);
            return (!royalTemplate.isEmpty() && matches.test(royalTemplate))
                    || matches.test(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE.getDefaultInstance());
        }
        if (!PigmeeStackData.is(stack, Variant.TRANSCENDENT)) return false;
        ItemStack bound = PigmeeStackData.template(stack);
        if (!bound.isEmpty()) return matches.test(bound);

        for (String path : DEFAULT_TRANSCENDENT_UPGRADES) {
            ItemStack template = PigmeeStackData.anvilItem(path);
            if (!template.isEmpty() && matches.test(template)) return true;
        }
        return matches.test(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE.getDefaultInstance());
    }

    public static ItemStack multipleTemplate(ItemStack stack) {
        if (!PigmeeStackData.is(stack, Variant.TRANSCENDENT)) return stack;
        ItemStack bound = PigmeeStackData.template(stack);
        return bound.isEmpty() ? PigmeeStackData.anvilItem("two_to_one_smithing_template") : bound;
    }

    public static ItemStack boundTemplate(ItemStack stack) {
        if (!PigmeeStackData.is(stack, Variant.TRANSCENDENT)) return stack;
        ItemStack bound = PigmeeStackData.template(stack);
        return bound.isEmpty() ? stack : bound;
    }

    public static boolean consumesTemplate(Player player, ItemStack template, RecipeHolder<?> recipe) {
        if (!PigmeeStackData.is(template, Variant.TRANSCENDENT)) return true;
        if (!(player.level() instanceof ServerLevel level) || recipe == null) return false;
        Identifier id = recipe.id().identifier();
        boolean anvilRecipe = id.getNamespace().equals("anvilcraft") || id.getNamespace().equals("anvilcraft_pigsplus")
                || id.getNamespace().equals(PigmeeCraft.MODID) && id.getPath().startsWith("anvilcraft/");
        int chance = PigmeeStackData.consumptionPercent(template);
        return !anvilRecipe && chance > 0 && level.getRandom().nextInt(100) < chance;
    }
}
