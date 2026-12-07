package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.block.FumoBlock;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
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
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** Renders Flying Pigmee with animated flapping wings, gentle hover, and luminous star-stone/feather glow. */
public final class FlyingPigmeeRendererHelper {
    public static final ModelResourceLocation BODY_MODEL = part("body");
    public static final ModelResourceLocation WING_LEFT_MODEL = part("wing_left");
    public static final ModelResourceLocation WING_RIGHT_MODEL = part("wing_right");
    public static final ModelResourceLocation WING_LEFT_EMISSIVE = part("wing_left_emissive");
    public static final ModelResourceLocation WING_RIGHT_EMISSIVE = part("wing_right_emissive");

    private static final float LEFT_PIVOT_X = 3.4F / 16.0F;
    private static final float RIGHT_PIVOT_X = 12.6F / 16.0F;
    private static final float WING_PIVOT_Y = 10.75F / 16.0F;
    private static final float WING_PIVOT_Z = 8.4F / 16.0F;
    private static final RandomSource RAND = RandomSource.create();

    private static Boolean wearerFlyingOverride = null;

    private FlyingPigmeeRendererHelper() {
    }

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(
                ResourceLocation.fromNamespaceAndPath(PigmeeCraft.MODID, "block/flying_pigmee/" + name));
    }

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        event.register(BODY_MODEL);
        event.register(WING_LEFT_MODEL);
        event.register(WING_RIGHT_MODEL);
        event.register(WING_LEFT_EMISSIVE);
        event.register(WING_RIGHT_EMISSIVE);
    }

    public static void setWearerFlying(LivingEntity wearer) {
        if (wearer instanceof Player player) {
            wearerFlyingOverride = player.getAbilities().flying || (!player.onGround() && player.isFallFlying());
        } else {
            wearerFlyingOverride = Boolean.FALSE;
        }
    }

    public static void clearWearerFlying() {
        wearerFlyingOverride = null;
    }

    static void renderBlock(
            FumoBlockEntity blockEntity,
            BlockState renderState,
            float partialTick,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay) {
        Level level = blockEntity.getLevel();
        float time = (level != null ? (level.getGameTime() + partialTick) : 0.0F)
                + (blockEntity.getBlockPos().hashCode() & 0xFF) * 0.29F;
        float hoverY = (0.65F + Mth.sin(time * 0.10F) * 0.45F) / 16.0F;
        float wingAngle = 16.0F + Mth.sin(time * 0.22F) * 18.0F;

        poseStack.pushPose();
        poseStack.translate(0.0D, hoverY, 0.0D);
        float facingRot = rotationFor(renderState);
        if (facingRot != 0.0F) {
            poseStack.translate(0.5D, 0.5D, 0.5D);
            poseStack.mulPose(Axis.YP.rotationDegrees(facingRot));
            poseStack.translate(-0.5D, -0.5D, -0.5D);
        }
        renderAnimatedParts(wingAngle, poseStack, buffers, packedLight, packedOverlay);
        poseStack.popPose();
    }

    static void renderItem(
            ItemDisplayContext displayContext,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay) {
        float wingAngle;
        if (displayContext == ItemDisplayContext.GUI || displayContext == ItemDisplayContext.FIXED) {
            wingAngle = 22.5F;
        } else {
            Minecraft mc = Minecraft.getInstance();
            float time = mc.level != null
                    ? (mc.level.getGameTime() + mc.getTimer().getGameTimeDeltaPartialTick(true))
                    : 0.0F;
            boolean flying = resolveWearerFlying(displayContext, mc);
            if (displayContext == ItemDisplayContext.HEAD) {
                wingAngle = flying
                        ? (14.0F + Mth.sin(time * 0.52F) * 26.0F)
                        : (18.0F + Mth.sin(time * 0.16F) * 10.0F);
            } else {
                wingAngle = 16.0F + Mth.sin(time * 0.22F) * 14.0F;
            }
        }
        renderAnimatedParts(wingAngle, poseStack, buffers, packedLight, packedOverlay);
    }

    private static boolean resolveWearerFlying(ItemDisplayContext context, Minecraft mc) {
        if (wearerFlyingOverride != null) {
            return wearerFlyingOverride;
        }
        if (context == ItemDisplayContext.HEAD && mc.player != null) {
            return mc.player.getAbilities().flying;
        }
        return false;
    }

    private static void renderAnimatedParts(
            float liftDegrees,
            PoseStack poseStack,
            MultiBufferSource buffers,
            int packedLight,
            int packedOverlay) {
        Minecraft mc = Minecraft.getInstance();
        BakedModel body = mc.getModelManager().getModel(BODY_MODEL);
        BakedModel leftWing = mc.getModelManager().getModel(WING_LEFT_MODEL);
        BakedModel rightWing = mc.getModelManager().getModel(WING_RIGHT_MODEL);
        BakedModel leftEmissive = mc.getModelManager().getModel(WING_LEFT_EMISSIVE);
        BakedModel rightEmissive = mc.getModelManager().getModel(WING_RIGHT_EMISSIVE);

        // Pass 1: render ALL cutout geometry before switching RenderType (MC 1.21 BufferSource shares fallback builder)
        VertexConsumer cutout = buffers.getBuffer(Sheets.cutoutBlockSheet());
        renderModelQuads(body, poseStack.last(), cutout, packedLight, packedOverlay, false);

        // Left wing rotates -liftDegrees around Z to lift upward
        poseStack.pushPose();
        poseStack.translate(LEFT_PIVOT_X, WING_PIVOT_Y, WING_PIVOT_Z);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-liftDegrees));
        poseStack.translate(-LEFT_PIVOT_X, -WING_PIVOT_Y, -WING_PIVOT_Z);
        renderModelQuads(leftWing, poseStack.last(), cutout, packedLight, packedOverlay, false);
        poseStack.popPose();

        // Right wing rotates +liftDegrees around Z to lift upward
        poseStack.pushPose();
        poseStack.translate(RIGHT_PIVOT_X, WING_PIVOT_Y, WING_PIVOT_Z);
        poseStack.mulPose(Axis.ZP.rotationDegrees(liftDegrees));
        poseStack.translate(-RIGHT_PIVOT_X, -WING_PIVOT_Y, -WING_PIVOT_Z);
        renderModelQuads(rightWing, poseStack.last(), cutout, packedLight, packedOverlay, false);
        poseStack.popPose();

        // Pass 2: render ALL emissive star-stone & feather-tip overlays together
        VertexConsumer emissive = buffers.getBuffer(RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_BLOCKS));

        poseStack.pushPose();
        poseStack.translate(LEFT_PIVOT_X, WING_PIVOT_Y, WING_PIVOT_Z);
        poseStack.mulPose(Axis.ZP.rotationDegrees(-liftDegrees));
        poseStack.translate(-LEFT_PIVOT_X, -WING_PIVOT_Y, -WING_PIVOT_Z);
        renderModelQuads(leftEmissive, poseStack.last(), emissive, LightTexture.FULL_BRIGHT, packedOverlay, true);
        poseStack.popPose();

        poseStack.pushPose();
        poseStack.translate(RIGHT_PIVOT_X, WING_PIVOT_Y, WING_PIVOT_Z);
        poseStack.mulPose(Axis.ZP.rotationDegrees(liftDegrees));
        poseStack.translate(-RIGHT_PIVOT_X, -WING_PIVOT_Y, -WING_PIVOT_Z);
        renderModelQuads(rightEmissive, poseStack.last(), emissive, LightTexture.FULL_BRIGHT, packedOverlay, true);
        poseStack.popPose();
    }

    private static void renderModelQuads(
            BakedModel model,
            PoseStack.Pose pose,
            VertexConsumer consumer,
            int packedLight,
            int packedOverlay,
            boolean unshaded) {
        if (model == Minecraft.getInstance().getModelManager().getMissingModel()) {
            return;
        }
        RenderType rt = unshaded ? RenderType.translucent() : RenderType.cutout();
        for (Direction dir : Direction.values()) {
            RAND.setSeed(42L);
            putQuads(pose, consumer, model.getQuads(null, dir, RAND, ModelData.EMPTY, rt),
                    packedLight, packedOverlay, unshaded);
        }
        RAND.setSeed(42L);
        putQuads(pose, consumer, model.getQuads(null, null, RAND, ModelData.EMPTY, rt),
                packedLight, packedOverlay, unshaded);
    }

    private static void putQuads(
            PoseStack.Pose pose,
            VertexConsumer consumer,
            List<BakedQuad> quads,
            int packedLight,
            int packedOverlay,
            boolean unshaded) {
        for (BakedQuad quad : quads) {
            float shade = unshaded ? 1.0F : shadeFor(quad);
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

    private static float rotationFor(BlockState state) {
        if (!state.hasProperty(FumoBlock.FACING)) {
            return 0.0F;
        }
        return switch (state.getValue(FumoBlock.FACING)) {
            case SOUTH -> -180.0F;
            case WEST -> -270.0F;
            case EAST -> -90.0F;
            default -> 0.0F;
        };
    }
}
