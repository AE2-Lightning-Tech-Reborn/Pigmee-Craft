package com.moakiee.pigmeecraft.item;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Reusable catalyst obtained by dropping an anvil onto an adult pig. The supporting block is
 * selected by the installed integrations.
 *
 * <p>The stack-sensitive remainder API is shared by vanilla crafting, AE2 pattern decoding and
 * Thunderbolt batch dispatch. Returning the exact input stack therefore lets one core serve an
 * entire batch without any Pigmee-specific crafting hook.
 */
public final class PigmeeCoreItem extends Item {
    public PigmeeCoreItem(Properties properties) {
        super(properties);
    }

    @Override
    public net.minecraft.world.item.ItemStackTemplate getCraftingRemainder(net.minecraft.world.item.ItemInstance instance) {
        return instance instanceof ItemStack stack
                ? net.minecraft.world.item.ItemStackTemplate.fromNonEmptyStack(stack.copyWithCount(1))
                : ((net.minecraft.world.item.ItemStackTemplate) instance).withCount(1);
    }
}
