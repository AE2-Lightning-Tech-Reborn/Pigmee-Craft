package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.config.PigmeeClientConfig;
import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.geometry.ItemQuads;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.joml.Vector3f;
import org.joml.Vector3fc;

final class PigmeeItemModel implements ItemModel {
    private final String kind;
    private final StandaloneModelKey<PigmeeModels.Baked> key;
    private final Renderer renderer = new Renderer();
    record Argument(PigmeeModels.Baked model, ItemDisplayContext context, float time, boolean flying, int color) {}

    PigmeeItemModel(String kind) {
        this.kind = kind;
        key = PigmeeModels.key("item/" + kind);
    }

    @Override
    public void update(ItemStackRenderState output, ItemStack stack, ItemModelResolver resolver,
            ItemDisplayContext context, ClientLevel level, ItemOwner owner, int seed) {
        var model = PigmeeModels.get(key);
        if (model == null) return;
        if (kind.equals("flying_pigmee_fumo")) {
            var body = PigmeeModels.get(PigmeeModels.key("block/flying_pigmee/body"));
            if (body == null) return;
            model = new PigmeeModels.Baked(body.geometry(), model.transforms());
        }
        var visibleModel = model;
        var minecraft = Minecraft.getInstance();
        float time = level == null ? 0 : level.getGameTime() % 24000L + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        var wearer = owner == null ? null : owner.asLivingEntity();
        boolean flying = wearer instanceof Player player && (player.getAbilities().flying || !player.onGround() && player.isFallFlying());
        int color = kind.equals("hakimi_fumo") ? 0xFFFFC45C : kind.equals("pigmee_fumo")
                && PigmeeEquipment.matchesRainbowName(stack.get(DataComponents.CUSTOM_NAME)) ? RainbowPigmeeColors.sheepColor() : -1;
        var argument = new Argument(model, context, time, flying, color);
        output.setAnimated();
        output.appendModelIdentityElement(argument);
        var layer = output.newLayer();
        layer.setItemTransform(model.transforms().getTransform(context));
        layer.setUsesBlockLight(true);
        if (!model.geometry().getAll().isEmpty()) layer.setParticleMaterial(new net.minecraft.client.resources.model.sprite.Material.Baked(
                model.geometry().getAll().getFirst().materialInfo().sprite(), false));
        layer.setExtents(() -> visibleModel.geometry().getAll().stream().flatMap(quad -> java.util.stream.IntStream.range(0, 4).mapToObj(quad::position)).toArray(Vector3fc[]::new));
        layer.setupSpecialModel(renderer, argument);
        if (stack.hasFoil()) layer.setFoilType(ItemStackRenderState.FoilType.STANDARD);
    }

    private final class Renderer implements SpecialModelRenderer<Argument> {
        @Override public Argument extractArgument(ItemStack stack) { return null; }
        @Override public void getExtents(Consumer<Vector3fc> output) { output.accept(new Vector3f()); output.accept(new Vector3f(1, 1, 1)); }

        @Override
        public void submit(Argument argument, PoseStack poses, SubmitNodeCollector collector,
                int light, int overlay, boolean foil, int outline) {
            if (argument == null) return;
            poses.pushPose();
            if (argument.context() == ItemDisplayContext.HEAD && PigmeeClientConfig.headPigmeeSpin()) {
                poses.translate(.5F, .5F, .5F);
                poses.rotateDegrees(Axis.YP, argument.time() % 60 * FumoBlockEntity.SPIN_DEGREES_PER_TICK);
                poses.translate(-.5F, -.5F, -.5F);
            }
            if (kind.equals("flying_pigmee_fumo")) FlyingPigmeeRendererHelper.submitItem(argument.context(), argument.time(), argument.flying(), poses, collector, light, overlay);
            else if (kind.equals("rainbow_pigmee_fumo") || kind.equals("hyperdimensional_pigmee_fumo")) {
                if (kind.equals("rainbow_pigmee_fumo")) RainbowPigmeeSurfaceLayer.submit(argument.model().geometry().getAll(), Direction.NORTH, poses, collector);
                else HyperdimensionalPigmeePortalLayer.submit(argument.model().geometry().getAll(), poses, collector);
                HyperdimensionalPigmeeTextureLayer.submit(0, poses, collector, overlay);
            } else collector.submitItem(poses, argument.context(), light, overlay, outline,
                    new int[]{argument.color()}, ItemQuads.split(argument.model().geometry().getAll()),
                    foil ? ItemStackRenderState.FoilType.STANDARD : ItemStackRenderState.FoilType.NONE);
            poses.popPose();
        }
    }
}
