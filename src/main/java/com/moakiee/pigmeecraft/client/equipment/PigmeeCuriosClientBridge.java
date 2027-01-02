package com.moakiee.pigmeecraft.client.equipment;

import com.moakiee.pigmeecraft.integration.anvilcraft.AnvilPigmees;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HeadedModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CustomHeadLayer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.client.ICurioRenderer;

public final class PigmeeCuriosClientBridge {
    private PigmeeCuriosClientBridge() {}
    public static void registerRenderers() {
        if (AnvilPigmees.loaded()) {
            for (AnvilPigmees.Variant variant : AnvilPigmees.Variant.values())
                ICurioRenderer.register(AnvilPigmees.item(variant), PigmeeHeadRenderer::new);
        }
        ICurioRenderer.register(PigmeeFumos.HAKIMI_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        ICurioRenderer.register(PigmeeFumos.WORLD_PIGMEE_ITEM.get(), PigmeeHeadRenderer::new);
        ICurioRenderer.register(PigmeeFumos.FLYING_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        ICurioRenderer.register(PigmeeFumos.WINGED_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        ICurioRenderer.register(PigmeeFumos.PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        ICurioRenderer.register(PigmeeFumos.RAINBOW_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        ICurioRenderer.register(PigmeeFumos.HYPERDIMENSIONAL_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
        ICurioRenderer.register(PigmeeFumos.CREATIVE_PIGMEE_FUMO_ITEM.get(), PigmeeHeadRenderer::new);
    }
    private static final class PigmeeHeadRenderer implements ICurioRenderer {
        @Override public <S extends LivingEntityRenderState, M extends EntityModel<? super S>> void render(
                ItemStack stack, SlotContext slot, PoseStack poses, SubmitNodeCollector collector, int light,
                S state, RenderLayerParent<S, M> parent, EntityRendererProvider.Context context, float yaw, float pitch) {
            if (!(parent.getModel() instanceof HeadedModel headed)) return;
            var wearer = slot.entity();
            poses.pushPose();
            if (state.isBaby && !(wearer instanceof Villager)) {
                poses.translate(0, .03125F, 0); poses.scale(.7F, .7F, .7F); poses.translate(0, 1, 0);
            }
            headed.translateToHead(poses);
            boolean villager = wearer instanceof Villager || wearer instanceof ZombieVillager;
            CustomHeadLayer.translateToHead(poses, villager ? new CustomHeadLayer.Transforms(.1875F, 0, 1) : CustomHeadLayer.Transforms.DEFAULT);
            var item = new ItemStackRenderState();
            context.getItemModelResolver().updateForLiving(item, stack, ItemDisplayContext.HEAD, wearer);
            item.submit(poses, collector, light, OverlayTexture.NO_OVERLAY, state.outlineColor);
            poses.popPose();
        }
    }
}
