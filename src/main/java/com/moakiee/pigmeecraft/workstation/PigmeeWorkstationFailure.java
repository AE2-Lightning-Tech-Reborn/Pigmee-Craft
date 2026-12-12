package com.moakiee.pigmeecraft.workstation;

import net.minecraft.network.chat.Component;

/** Keeps server diagnostics separate from the message translated by the player's client. */
public final class PigmeeWorkstationFailure extends IllegalStateException {
    private final String reason;

    PigmeeWorkstationFailure(String reason, String diagnostic) {
        super(diagnostic);
        this.reason = reason;
    }

    public static Component message(RuntimeException failure) {
        String reason = failure instanceof PigmeeWorkstationFailure known ? known.reason : "unavailable";
        return Component.translatable("message.pigmeecraft.workstation." + reason);
    }
}
