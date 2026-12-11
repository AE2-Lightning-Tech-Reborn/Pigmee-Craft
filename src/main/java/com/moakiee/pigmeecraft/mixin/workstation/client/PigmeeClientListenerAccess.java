package com.moakiee.pigmeecraft.mixin.workstation.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientPacketListener.class)
public interface PigmeeClientListenerAccess {
    @Accessor("level")
    void pigmeecraft$setLevel(ClientLevel level);

    @Accessor("levelData")
    void pigmeecraft$setLevelData(ClientLevel.ClientLevelData levelData);
}
