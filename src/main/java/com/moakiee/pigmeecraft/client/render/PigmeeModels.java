package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;

/** Immutable model geometry shared by item and block-entity submissions. */
public final class PigmeeModels {
    private static final Map<Identifier, StandaloneModelKey<Baked>> KEYS = new LinkedHashMap<>();
    public record Baked(QuadCollection geometry, ItemTransforms transforms) {}

    private PigmeeModels() {}

    public static StandaloneModelKey<Baked> key(String path) {
        var id = PigmeeCraft.id(path);
        return KEYS.computeIfAbsent(id, ignored -> new StandaloneModelKey<>(id::toString));
    }

    public static void register(ModelEvent.RegisterStandalone event) {
        KEYS.forEach((id, key) -> event.register(key, new SimpleUnbakedStandaloneModel<>(id,
                (model, baker, name) -> new Baked(model.bakeTopGeometry(model.getTopTextureSlots(), baker,
                        net.minecraft.client.renderer.block.dispatch.BlockModelRotation.IDENTITY), model.getTopTransforms()))));
    }

    public static Baked get(StandaloneModelKey<Baked> key) {
        return Minecraft.getInstance().getModelManager().getStandaloneModel(key);
    }

    public static List<BakedQuad> block(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        var model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
        var parts = new ArrayList<BlockStateModelPart>();
        model.collectParts(level, pos, state, RandomSource.create(42), parts);
        var quads = new ArrayList<BakedQuad>();
        for (var part : parts) {
            for (var side : Direction.values()) quads.addAll(part.getQuads(side));
            quads.addAll(part.getQuads(null));
        }
        return List.copyOf(quads);
    }

    public static int[] colors(BlockState state, BlockAndTintGetter level, BlockPos pos) {
        return Minecraft.getInstance().getBlockColors().getTintSources(state).stream()
                .mapToInt(source -> level == BlockAndTintGetter.EMPTY ? source.color(state) : source.colorInWorld(state, level, pos)).toArray();
    }

    public static void submit(List<BakedQuad> quads, PoseStack poses, SubmitNodeCollector collector,
            int light, int overlay, int[] colors, boolean emissive) {
        Map<RenderType, List<BakedQuad>> groups = new LinkedHashMap<>();
        for (var quad : quads) groups.computeIfAbsent(emissive ? net.minecraft.client.renderer.rendertype.RenderTypes.entityTranslucentEmissive(quad.materialInfo().sprite().atlasLocation()) : quad.materialInfo().itemRenderType(), ignored -> new ArrayList<>()).add(quad);
        groups.forEach((type, group) -> collector.submitCustomGeometry(poses, type, (pose, consumer) -> {
            for (var quad : group) {
                var info = quad.materialInfo();
                int color = info.isTinted() && info.tintIndex() < colors.length ? colors[info.tintIndex()] : -1;
                var direction = info.shadeDirectionOverride() != null ? info.shadeDirectionOverride() : quad.direction();
                float shade = emissive ? 1 : switch (direction) {
                    case DOWN -> .5F;
                    case UP -> 1F;
                    case NORTH, SOUTH -> .8F;
                    case EAST, WEST -> .6F;
                };
                var instance = new com.mojang.blaze3d.vertex.QuadInstance();
                instance.setColor(color);
                instance.scaleColor(shade);
                instance.setLightCoords(emissive ? net.minecraft.util.LightCoordsUtil.FULL_BRIGHT : light);
                instance.setOverlayCoords(overlay);
                consumer.putBakedQuad(pose, quad, instance);
            }
        }));
    }
}
