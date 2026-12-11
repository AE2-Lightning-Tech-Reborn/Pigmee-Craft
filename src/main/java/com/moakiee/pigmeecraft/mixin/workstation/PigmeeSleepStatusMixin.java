package com.moakiee.pigmeecraft.mixin.workstation;

import com.moakiee.pigmeecraft.workstation.PigmeeServerPlayer;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.SleepStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** The sleep quorum is based on real players present in the dimension. */
@Mixin(SleepStatus.class)
public abstract class PigmeeSleepStatusMixin {
    @ModifyVariable(method = {"update", "areEnoughDeepSleeping"}, at = @At("HEAD"), argsOnly = true)
    private List<ServerPlayer> pigmeecraft$sleepParticipants(List<ServerPlayer> players) {
        for (var player : players) {
            if (player instanceof PigmeeServerPlayer) {
                return players.stream().filter(p -> !(p instanceof PigmeeServerPlayer)).toList();
            }
        }
        return players;
    }
}
