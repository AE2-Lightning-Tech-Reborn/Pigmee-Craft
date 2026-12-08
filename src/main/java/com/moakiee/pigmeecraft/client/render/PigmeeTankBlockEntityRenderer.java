package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.block.PigmeeBankBlock;
import com.moakiee.pigmeecraft.blockentity.PigmeeTankBlockEntity;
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
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.fluids.FluidStack;
import org.joml.Matrix4f;

/** Renders stored liquid inside Pigmee Tank along with a miniature swim-ring Pigmee bobbing and paddling on the surface. */
public final class PigmeeTankBlockEntityRenderer implements BlockEntityRenderer<PigmeeTankBlockEntity> {
    public static final ModelResourceLocation FLOATIE_MODEL = ModelResourceLocation.standalone(
            ResourceLocation.fromNamespaceAndPath(PigmeeCraft.MODID, "block/pigmee_tank_floatie"));
    public static final ModelResourceLocation[] FLOATIE_LEGS = {
            legModel(0), legModel(1), legModel(2), legModel(3)
    };
    private static final float[] LEG_PIVOT_X = { 6.85F / 16.0F, 9.15F / 16.0F, 6.85F / 16.0F, 9.15F / 16.0F };
    private static final float[] LEG_PIVOT_Z = { 6.45F / 16.0F, 6.45F / 16.0F, 9.55F / 16.0F, 9.55F / 16.0F };
    private static final float LEG_PIVOT_Y = 0.25F / 16.0F;

    private static ModelResourceLocation legModel(int index) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(PigmeeCraft.MODID, "block/pigmee_tank/floatie_leg_" + index));
    }

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(FLOATIE_MODEL);
        for (ModelResourceLocation leg : FLOATIE_LEGS) {
            event.register(leg);
        }
    }

    private static final float INNER_MIN = 2.08F / 16.0F;
    private static final float INNER_MAX = 13.92F / 16.0F;
    private static final float FLUID_MIN_Y = 2.05F / 16.0F;
    private static final float FLUID_MAX_Y = 13.85F / 16.0F;
    // Clamp the floating swim-ring Pigmee so it sits cleanly inside the cavity without poking through top/bottom caps.
    private static final float FLOATIE_EMPTY_Y = 2.70F / 16.0F;
    private static final float FLOATIE_FLOOR_Y = 2.75F / 16.0F;
    private static final float FLOATIE_CEILING_Y = 10.0F / 16.0F;
    private static final RandomSource RAND = RandomSource.create();

    public PigmeeTankBlockEntityRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(
            PigmeeTankBlockEntity tank,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        FluidStack fluidType = tank.storedType();
        long amount = tank.available().longValue();
        boolean hasFluid = !fluidType.isEmpty() && amount > 0L;

        float fluidTopY = FLUID_MIN_Y;
        int fluidLight = packedLight;
        if (hasFluid) {
            float ratio = Mth.clamp((float) amount / (float) PigmeeTankBlockEntity.CAPACITY, 0.05F, 1.0F);
            fluidTopY = Mth.lerp(ratio, FLUID_MIN_Y, FLUID_MAX_Y);
            fluidLight = combinedFluidLight(fluidType, packedLight);
            renderFluidVolume(fluidType, fluidTopY, poseStack, bufferSource, fluidLight, packedOverlay);
        }

        renderFloatingPigmee(tank, hasFluid, fluidTopY, partialTick, poseStack, bufferSource, fluidLight, packedOverlay);
    }

    private static int combinedFluidLight(FluidStack fluid, int packedLight) {
        int emission = fluid.getFluid().getFluidType().getLightLevel(fluid);
        if (emission <= 0) {
            return packedLight;
        }
        int blockLight = Math.max(LightTexture.block(packedLight), emission);
        int skyLight = LightTexture.sky(packedLight);
        return LightTexture.pack(blockLight, skyLight);
    }

    private static void renderFluidVolume(
            FluidStack fluid,
            float topY,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        IClientFluidTypeExtensions ext = IClientFluidTypeExtensions.of(fluid.getFluid());
        ResourceLocation stillTex = ext.getStillTexture(fluid);
        if (stillTex == null) {
            return;
        }
        TextureAtlasSprite sprite = Minecraft.getInstance()
                .getTextureAtlas(TextureAtlas.LOCATION_BLOCKS)
                .apply(stillTex);
        int tint = ext.getTintColor(fluid);
        float a = ((tint >>> 24) & 0xFF) / 255.0F;
        if (a <= 0.01F) {
            a = 1.0F;
        }
        float r = ((tint >>> 16) & 0xFF) / 255.0F;
        float g = ((tint >>> 8) & 0xFF) / 255.0F;
        float b = (tint & 0xFF) / 255.0F;

        // Render on Sheets.translucentCullBlockSheet() so the fluid flushes BEFORE the chunk translucent
        // glass shell, avoiding depth-buffer occlusion from the outer glass panes.
        VertexConsumer vc = bufferSource.getBuffer(Sheets.translucentCullBlockSheet());
        PoseStack.Pose pose = poseStack.last();
        Matrix4f mat = pose.pose();

        float u0 = sprite.getU0();
        float u1 = sprite.getU1();
        float v0 = sprite.getV0();
        float v1 = sprite.getV1();
        float heightFrac = Mth.clamp((topY - FLUID_MIN_Y) / (FLUID_MAX_Y - FLUID_MIN_Y), 0.02F, 1.0F);
        float vSide1 = Mth.lerp(heightFrac, v0, v1);

        // Top surface (+Y, CCW outward)
        quad(vc, pose, mat,
                INNER_MIN, topY, INNER_MIN,
                INNER_MIN, topY, INNER_MAX,
                INNER_MAX, topY, INNER_MAX,
                INNER_MAX, topY, INNER_MIN,
                u0, v0, u1, v1, r, g, b, a, 0.0F, 1.0F, 0.0F, packedLight, packedOverlay);

        // Four vertical sides (CCW outward normals so front faces are never back-face culled)
        float sr = r * 0.88F, sg = g * 0.88F, sb = b * 0.88F;
        // North (-Z)
        quad(vc, pose, mat,
                INNER_MIN, topY, INNER_MIN,
                INNER_MAX, topY, INNER_MIN,
                INNER_MAX, FLUID_MIN_Y, INNER_MIN,
                INNER_MIN, FLUID_MIN_Y, INNER_MIN,
                u0, v0, u1, vSide1, sr, sg, sb, a, 0.0F, 0.0F, -1.0F, packedLight, packedOverlay);
        // South (+Z)
        quad(vc, pose, mat,
                INNER_MAX, topY, INNER_MAX,
                INNER_MIN, topY, INNER_MAX,
                INNER_MIN, FLUID_MIN_Y, INNER_MAX,
                INNER_MAX, FLUID_MIN_Y, INNER_MAX,
                u0, v0, u1, vSide1, sr, sg, sb, a, 0.0F, 0.0F, 1.0F, packedLight, packedOverlay);
        // West (-X)
        float er = r * 0.78F, eg = g * 0.78F, eb = b * 0.78F;
        quad(vc, pose, mat,
                INNER_MIN, topY, INNER_MAX,
                INNER_MIN, topY, INNER_MIN,
                INNER_MIN, FLUID_MIN_Y, INNER_MIN,
                INNER_MIN, FLUID_MIN_Y, INNER_MAX,
                u0, v0, u1, vSide1, er, eg, eb, a, -1.0F, 0.0F, 0.0F, packedLight, packedOverlay);
        // East (+X)
        quad(vc, pose, mat,
                INNER_MAX, topY, INNER_MIN,
                INNER_MAX, topY, INNER_MAX,
                INNER_MAX, FLUID_MIN_Y, INNER_MAX,
                INNER_MAX, FLUID_MIN_Y, INNER_MIN,
                u0, v0, u1, vSide1, er, eg, eb, a, 1.0F, 0.0F, 0.0F, packedLight, packedOverlay);
    }

    private static void renderFloatingPigmee(
            PigmeeTankBlockEntity tank,
            boolean hasFluid,
            float fluidTopY,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource bufferSource,
            int packedLight,
            int packedOverlay) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel model = mc.getModelManager().getModel(FLOATIE_MODEL);
        if (model == mc.getModelManager().getMissingModel()) {
            return;
        }

        float baseYaw = facingYaw(tank.getBlockState());
        float y;
        float sway = 0.0F;
        float yaw = baseYaw;
        float stride = 0.0F;
        if (hasFluid) {
            Level level = tank.getLevel();
            float time = (level != null ? (level.getGameTime() + partialTick) : 0.0F)
                    + (tank.getBlockPos().hashCode() & 0xFF) * 0.37F;
            float bob = Mth.sin(time * 0.09F) * (0.42F / 16.0F);
            sway = Mth.sin(time * 0.065F) * 4.5F;
            yaw = baseYaw + Mth.sin(time * 0.025F) * 18.0F;
            // Gentle doggy-paddle leg swing matching RunningWheelRenderer's diagonal gait
            stride = Mth.sin(time * 0.24F);
            y = Mth.clamp(fluidTopY + bob, FLOATIE_FLOOR_Y, FLOATIE_CEILING_Y);
        } else {
            // Sit patiently on the empty tank floor waiting for a bath!
            y = FLOATIE_EMPTY_Y;
        }

        poseStack.pushPose();
        poseStack.translate(0.5D, y, 0.5D);
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.ZP.rotationDegrees(sway));
        poseStack.translate(-0.5D, 0.0D, -0.5D);

        VertexConsumer vc = bufferSource.getBuffer(Sheets.cutoutBlockSheet());
        renderBakedPart(model, poseStack.last(), vc, packedLight, packedOverlay);

        for (int i = 0; i < FLOATIE_LEGS.length; i++) {
            BakedModel legModel = mc.getModelManager().getModel(FLOATIE_LEGS[i]);
            if (legModel == mc.getModelManager().getMissingModel()) {
                continue;
            }
            float swingDeg = stride * ((i == 0 || i == 3) ? 28.0F : -28.0F);
            poseStack.pushPose();
            poseStack.translate(LEG_PIVOT_X[i], LEG_PIVOT_Y, LEG_PIVOT_Z[i]);
            poseStack.mulPose(Axis.XP.rotationDegrees(swingDeg));
            poseStack.translate(-LEG_PIVOT_X[i], -LEG_PIVOT_Y, -LEG_PIVOT_Z[i]);
            renderBakedPart(legModel, poseStack.last(), vc, packedLight, packedOverlay);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    private static void renderBakedPart(
            BakedModel model,
            PoseStack.Pose pose,
            VertexConsumer vc,
            int packedLight,
            int packedOverlay) {
        for (Direction dir : Direction.values()) {
            RAND.setSeed(42L);
            putQuads(pose, vc, model.getQuads(null, dir, RAND, ModelData.EMPTY, RenderType.cutout()),
                    packedLight, packedOverlay);
        }
        RAND.setSeed(42L);
        putQuads(pose, vc, model.getQuads(null, null, RAND, ModelData.EMPTY, RenderType.cutout()),
                packedLight, packedOverlay);
    }

    private static float facingYaw(BlockState state) {
        if (!state.hasProperty(PigmeeBankBlock.FACING)) {
            return 0.0F;
        }
        return switch (state.getValue(PigmeeBankBlock.FACING)) {
            case SOUTH -> 180.0F;
            case WEST -> 90.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
    }

    private static void putQuads(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            List<BakedQuad> quads,
            int packedLight,
            int packedOverlay) {
        for (BakedQuad quad : quads) {
            float shade = shadeFor(quad);
            consumer.putBulkData(pose, quad, shade, shade, shade, 1.0F, packedLight, packedOverlay);
        }
    }

    private static float shadeFor(BakedQuad quad) {
        if (!quad.isShade() || quad.getDirection() == null) {
            return 1.0F;
        }
        return switch (quad.getDirection()) {
            case DOWN -> 0.55F;
            case UP -> 1.0F;
            case NORTH, SOUTH -> 0.85F;
            case EAST, WEST -> 0.72F;
        };
    }

    private static void quad(
            VertexConsumer vc,
            PoseStack.Pose pose,
            Matrix4f mat,
            float x0, float y0, float z0,
            float x1, float y1, float z1,
            float x2, float y2, float z2,
            float x3, float y3, float z3,
            float u0, float v0, float u1, float v1,
            float r, float g, float b, float a,
            float nx, float ny, float nz,
            int light, int overlay) {
        vc.addVertex(mat, x0, y0, z0).setColor(r, g, b, a).setUv(u0, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x1, y1, z1).setColor(r, g, b, a).setUv(u1, v0).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x2, y2, z2).setColor(r, g, b, a).setUv(u1, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
        vc.addVertex(mat, x3, y3, z3).setColor(r, g, b, a).setUv(u0, v1).setOverlay(overlay).setLight(light).setNormal(pose, nx, ny, nz);
    }
}
