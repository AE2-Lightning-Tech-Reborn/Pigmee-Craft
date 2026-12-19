package com.moakiee.pigmeecraft.gametest;

import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

public final class TestTransfers {
    private TestTransfers() {}

    public static int insertItem(ResourceHandler<ItemResource> handler, int slot, ItemStack stack, boolean simulate) {
        try (var tx = Transaction.openRoot()) {
            int inserted = handler.insert(slot, ItemResource.of(stack), stack.getCount(), tx);
            if (!simulate) tx.commit();
            return inserted;
        }
    }

    public static int extractItem(ResourceHandler<ItemResource> handler, int slot, int amount, boolean simulate) {
        try (var tx = Transaction.openRoot()) {
            int extracted = handler.extract(slot, handler.getResource(slot), amount, tx);
            if (!simulate) tx.commit();
            return extracted;
        }
    }

    public static int fill(ResourceHandler<FluidResource> handler, FluidStack stack, boolean simulate) {
        try (var tx = Transaction.openRoot()) {
            int inserted = handler.insert(FluidResource.of(stack), stack.getAmount(), tx);
            if (!simulate) tx.commit();
            return inserted;
        }
    }
}
