package com.moakiee.pigmeecraft.client.workstation;

public interface PigmeeHandRenderAccess {
    record Cache(net.minecraft.world.item.ItemStack main, net.minecraft.world.item.ItemStack off,
            float mainHeight, float oldMainHeight, float offHeight, float oldOffHeight) {}
    void pigmeecraft$clearHands();
    PigmeeRenderPlayer pigmeecraft$renderPlayer();
    PigmeeRenderPlayer pigmeecraft$prepareRenderPlayer();
}
