package com.moakiee.pigmeecraft.integration.lt;

import com.moakiee.pigmeecraft.integration.ae2.Ae2BlockEntities;
import com.moakiee.ae2lt.blockentity.CrystalCatalyzerBlockEntity;
import com.moakiee.ae2lt.client.render.CrystalCatalyzerRenderer;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.client.model.pipeline.VertexConsumerWrapper;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/** Client-only LT types, reached only after the optional dependency check. */
public final class LightningTechClientIntegration {
    public static final net.minecraft.util.context.ContextKey<Boolean> LIGHTNING_TINT = new net.minecraft.util.context.ContextKey<>(
            com.moakiee.pigmeecraft.PigmeeCraft.id("lightning_tint"));
    private LightningTechClientIntegration() {}

    public static void registerModifiers(net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(net.minecraft.client.renderer.entity.LightningBoltRenderer.class, (bolt, state) -> {
            var player = net.minecraft.client.Minecraft.getInstance().player;
            state.setRenderData(LIGHTNING_TINT, player != null && LightningTechPigmeeFeatures.shouldTintLightning(player, bolt));
        });
    }

    public static VertexConsumer pinkLightning(VertexConsumer vertices) {
        return new VertexConsumerWrapper(vertices) {
            @Override
            public VertexConsumer setColor(int red, int green, int blue, int alpha) {
                parent.setColor(255, 186, 211, alpha);
                return this;
            }
        };
    }

    @SuppressWarnings("unchecked")
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        var type = (BlockEntityType<CrystalCatalyzerBlockEntity>) (BlockEntityType<?>) Ae2BlockEntities.PIGMEE_CRYSTAL_CATALYZER.get();
        event.registerBlockEntityRenderer(type, CrystalCatalyzerRenderer::new);
    }
}
