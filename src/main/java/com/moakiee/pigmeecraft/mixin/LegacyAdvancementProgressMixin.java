package com.moakiee.pigmeecraft.mixin;

import com.google.gson.JsonElement;
import com.moakiee.pigmeecraft.migration.LegacyProgressMigration;
import net.minecraft.server.PlayerAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(PlayerAdvancements.class)
public abstract class LegacyAdvancementProgressMixin {
    @ModifyArg(method = "load", at = @At(value = "INVOKE",
            target = "Lcom/google/gson/TypeAdapter;fromJsonTree(Lcom/google/gson/JsonElement;)Ljava/lang/Object;", remap = false), index = 0)
    private JsonElement pigmeecraft$migrateProgress(JsonElement json) {
        return LegacyProgressMigration.migrate(json);
    }
}
