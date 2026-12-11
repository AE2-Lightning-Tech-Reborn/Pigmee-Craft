package com.moakiee.pigmeecraft.mixin.core.migration;

import com.google.gson.JsonElement;
import com.moakiee.pigmeecraft.migration.LegacyProgressMigration;
import net.minecraft.server.PlayerAdvancements;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(PlayerAdvancements.class)
public abstract class LegacyAdvancementProgressMixin {
    @ModifyVariable(method = "load", at = @At("STORE"), ordinal = 0)
    private JsonElement pigmeecraft$migrateProgress(JsonElement json) {
        return LegacyProgressMigration.migrate(json);
    }
}
