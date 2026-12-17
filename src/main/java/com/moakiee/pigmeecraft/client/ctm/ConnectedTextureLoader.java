package com.moakiee.pigmeecraft.client.ctm;

import com.google.gson.JsonObject;
import java.util.Locale;
import net.minecraft.resources.Identifier;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.block.state.properties.SlabType;

/** Reads legacy CTM model JSON fields into {@link ConnectedTextureGeometry}. */
public final class ConnectedTextureLoader {
    private ConnectedTextureLoader() {}

    public static ConnectedTextureGeometry read(JsonObject json) {
        var textures = GsonHelper.getAsJsonObject(json, "textures");
        var slabType = json.has("slab_type")
                ? SlabType.valueOf(GsonHelper.getAsString(json, "slab_type").toUpperCase(Locale.ROOT))
                : null;
        return new ConnectedTextureGeometry(
                Identifier.parse(GsonHelper.getAsString(json, "connection", "pigmeecraft:same_block")),
                Identifier.parse(GsonHelper.getAsString(textures, "base")),
                Identifier.parse(GsonHelper.getAsString(textures, "ctm")),
                textures.has("overlay") ? Identifier.parse(GsonHelper.getAsString(textures, "overlay")) : null,
                GsonHelper.getAsString(json, "render_type", "minecraft:translucent"),
                GsonHelper.getAsBoolean(json, "ambientocclusion", true),
                GsonHelper.getAsBoolean(json, "gui3d", true),
                GsonHelper.getAsBoolean(json, "uses_block_light", true),
                slabType,
                GsonHelper.getAsInt(json, "tint_index", -1));
    }
}
