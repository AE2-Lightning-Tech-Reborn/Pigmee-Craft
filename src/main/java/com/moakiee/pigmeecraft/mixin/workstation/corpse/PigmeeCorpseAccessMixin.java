package com.moakiee.pigmeecraft.mixin.workstation.corpse;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.moakiee.pigmeecraft.workstation.PigmeeWorkstationRuntime;
import java.util.UUID;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "de.maxhenkel.corpse.entities.CorpseEntity", remap = false)
public abstract class PigmeeCorpseAccessMixin {
    @WrapOperation(method = {"interact", "m_6096_"},
            at = @At(value = "INVOKE", target = "Ljava/util/UUID;equals(Ljava/lang/Object;)Z"),
            require = 0)
    private boolean pigmeecraft$checkWorkstationOwner(UUID playerId, Object corpseId, Operation<Boolean> original,
            Player player, InteractionHand hand) {
        return original.call(playerId, corpseId)
                || player instanceof ServerPlayer owner && corpseId instanceof UUID actorId
                && PigmeeWorkstationRuntime.ownsDeadActor(owner, actorId);
    }
}
