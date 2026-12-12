package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.integration.cataclysm.CataclysmPigmees.Variant;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

final class CataclysmPigmeeRenderer {
    private static final RandomSource RAND = RandomSource.create();

    // Pivots use the same 16-unit coordinates as the north-facing JSON models.
    private record Part(Variant variant, ModelResourceLocation model, Axis axis, float x, float y, float z,
                        int period, float amplitude, float phase) {
        Part(Variant variant, String name, Axis axis, float x, float y, float z,
             int period, float amplitude, float phase) {
            this(variant, ModelResourceLocation.standalone(
                    ResourceLocation.fromNamespaceAndPath(PigmeeCraft.MODID, "block/" + variant.id + "/" + name)),
                    axis, x, y, z, period, amplitude, phase);
        }

        static Part body(Variant variant) {
            return new Part(variant, "body", Axis.YP, 0, 0, 0, 1, 0, 0);
        }
    }

    private static final List<Part> PARTS = List.of(
            Part.body(Variant.SCYLLA),
            new Part(Variant.SCYLLA, "left", Axis.ZP, 4.7F, 9, 7.75F, 60, 10, 0),
            new Part(Variant.SCYLLA, "right", Axis.ZP, 11.3F, 9, 7.75F, 60, -10, 1.8F),
            Part.body(Variant.MALEDICTUS),
            new Part(Variant.MALEDICTUS, "left", Axis.ZP, 4, 7, 8, 40, 13, 0),
            new Part(Variant.MALEDICTUS, "right", Axis.ZP, 12, 7, 8, 40, -13, 0),
            Part.body(Variant.LEVIATHAN),
            new Part(Variant.LEVIATHAN, "tail", Axis.YP, 8, 6, 14.75F, 48, 23, 0));

    private CataclysmPigmeeRenderer() {}

    static void registerModels(ModelEvent.RegisterAdditional event) {
        PARTS.forEach(part -> event.register(part.model));
    }

    static void render(Variant variant, BlockState state, float time, PoseStack poses,
                       MultiBufferSource buffers, int light, int overlay) {
        VertexConsumer vertices = buffers.getBuffer(Sheets.cutoutBlockSheet());
        var models = Minecraft.getInstance().getModelManager();
        poses.pushPose();
        poses.translate(0.5, 0, 0.5);
        poses.mulPose(Axis.YP.rotationDegrees(FlyingPigmeeRendererHelper.rotationFor(state)));
        poses.translate(-0.5, 0, -0.5);
        for (Part part : PARTS) {
            if (part.variant != variant) continue;
            poses.pushPose();
            if (part.amplitude != 0) {
                float angle = part.amplitude * Mth.sin(time * Mth.TWO_PI / part.period + part.phase);
                poses.translate(part.x / 16, part.y / 16, part.z / 16);
                poses.mulPose(part.axis.rotationDegrees(angle));
                poses.translate(-part.x / 16, -part.y / 16, -part.z / 16);
            }
            renderPartQuads(models.getModel(part.model), poses.last(), vertices, light, overlay);
            poses.popPose();
        }
        poses.popPose();
    }

    private static void renderPartQuads(BakedModel model, PoseStack.Pose pose, VertexConsumer vertices,
                                        int packedLight, int overlay) {
        if (model == Minecraft.getInstance().getModelManager().getMissingModel()) {
            return;
        }
        RenderType rt = RenderType.cutout();
        for (Direction dir : Direction.values()) {
            RAND.setSeed(42L);
            putQuads(pose, vertices, model.getQuads(null, dir, RAND, ModelData.EMPTY, rt), packedLight, overlay);
        }
        RAND.setSeed(42L);
        putQuads(pose, vertices, model.getQuads(null, null, RAND, ModelData.EMPTY, rt), packedLight, overlay);
    }

    private static void putQuads(PoseStack.Pose pose, VertexConsumer vertices, List<BakedQuad> quads,
                                 int packedLight, int overlay) {
        for (BakedQuad quad : quads) {
            boolean emissive = !quad.isShade();
            float shade = emissive ? 1.0F : shadeFor(quad);
            int quadLight = emissive ? LightTexture.FULL_BRIGHT : packedLight;
            vertices.putBulkData(pose, quad, shade, shade, shade, 1.0F, quadLight, overlay);
        }
    }

    private static float shadeFor(BakedQuad quad) {
        if (quad.getDirection() == null) {
            return 1.0F;
        }
        return switch (quad.getDirection()) {
            case DOWN -> 0.55F;
            case UP -> 1.0F;
            case NORTH, SOUTH -> 0.85F;
            case EAST, WEST -> 0.72F;
        };
    }
}
