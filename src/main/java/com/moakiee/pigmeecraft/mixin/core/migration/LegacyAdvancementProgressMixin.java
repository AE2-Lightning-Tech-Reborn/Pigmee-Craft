package com.moakiee.pigmeecraft.mixin.core.migration;

import com.google.gson.JsonElement;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.moakiee.pigmeecraft.migration.LegacyProgressMigration;
import net.minecraft.server.PlayerAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PlayerAdvancements.class)
public abstract class LegacyAdvancementProgressMixin {
    @ModifyExpressionValue(method = "load(Lnet/minecraft/server/ServerAdvancementManager;)V",
            at = @At(value = "INVOKE",
                    target = "Lcom/google/gson/internal/Streams;parse(Lcom/google/gson/stream/JsonReader;)Lcom/google/gson/JsonElement;",
                    remap = false), allow = 1)
    private JsonElement pigmeecraft$migrateProgress(JsonElement json) {
        return LegacyProgressMigration.migrate(json);
    }
}
