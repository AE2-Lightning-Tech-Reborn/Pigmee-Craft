package com.moakiee.pigmeecraft.client.workstation;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;

/** Dedicated quadruped armor geometry and item mounts in the Fumo's block coordinates. */
public final class PigmeeGearRenderer {
    private static ArmorLayer armor;
    private PigmeeGearRenderer() {}
    public static void clear() { armor = null; }
    static void render(AbstractClientPlayer player, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        var mc = Minecraft.getInstance();
        if (player.isInvisible() || mc.options.getCameraType().isFirstPerson() && mc.gameRenderer.getMainCamera().getEntity() == player) return;
        if (armor == null) armor = new ArmorLayer(mc);
        pose.pushPose(); pose.translate(.5, 0, .5); pose.scale(1, -1, -1);
        armor.render(pose, buffers, light, player, 0, 0, partial, player.tickCount + partial, 0, 0); pose.popPose();
        for (var slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            var item = player.getItemBySlot(slot);
            if (item.getItem() instanceof net.minecraft.world.item.ArmorItem equipment && equipment.getMaterial().value().layers().isEmpty()) equipment(player, item, slot, pose, buffers, light);
        }
        hand(player, player.getMainHandItem(), player.getMainArm(), pose, buffers, light);
        hand(player, player.getOffhandItem(), player.getMainArm().getOpposite(), pose, buffers, light);
        if (!player.getItemBySlot(EquipmentSlot.HEAD).isEmpty() && !(player.getItemBySlot(EquipmentSlot.HEAD).getItem() instanceof net.minecraft.world.item.ArmorItem))
            mounted(player, player.getItemBySlot(EquipmentSlot.HEAD), "head", 0, pose, buffers, light);
        if (ModList.get().isLoaded("curios")) {
            int index = 0;
            for (var item : com.moakiee.pigmeecraft.integration.curios.PigmeeCuriosIntegration.visibleItems(player)) mounted(player, item.stack(), item.slot(), index++, pose, buffers, light);
        }
    }
    private static void hand(AbstractClientPlayer player, ItemStack item, HumanoidArm arm, PoseStack pose, MultiBufferSource buffers, int light) {
        if (item.isEmpty()) return;
        pose.pushPose(); boolean left = arm == HumanoidArm.LEFT;
        pose.translate(left ? .9 : .1, .38, .26); pose.scale(.65F, .65F, .65F);
        pose.mulPose(Axis.XP.rotationDegrees(-90)); pose.mulPose(Axis.YP.rotationDegrees(180));
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, item, left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left, pose, buffers, light);
        pose.popPose();
    }
    private static void mounted(AbstractClientPlayer player, ItemStack item, String slot, int index, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        boolean head = slot.equals("head");
        pose.translate(head ? .5 : index % 2 == 0 ? .08 : .92, head ? .91 + .12 * index : .5 - .09 * (index / 2), head ? .58 : .65);
        pose.scale(.45F, .45F, .45F);
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, item, head ? ItemDisplayContext.NONE : ItemDisplayContext.FIXED, false, pose, buffers, light);
        pose.popPose();
    }
    private static void equipment(AbstractClientPlayer player, ItemStack item, EquipmentSlot slot, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        switch (slot) {
            case HEAD -> pose.translate(.5, .72, .14);
            case CHEST -> { pose.translate(.5, .43, .98); pose.mulPose(Axis.YP.rotationDegrees(180)); }
            case LEGS -> pose.translate(.86, .18, .66);
            case FEET -> pose.translate(.14, .09, .66);
            default -> throw new IllegalArgumentException("armor slot");
        }
        pose.scale(.45F, .45F, .45F);
        Minecraft.getInstance().gameRenderer.itemInHandRenderer.renderItem(player, item, ItemDisplayContext.NONE, false, pose, buffers, light);
        pose.popPose();
    }
    private static HumanoidModel<AbstractClientPlayer> model(boolean inner) {
        var mesh = new MeshDefinition(); var root = mesh.getRoot(); var inflate = new CubeDeformation(inner ? .12F : .3F);
        root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(0, 0).addBox(-4, -11, -4, 8, 3, 8, inflate), PartPose.offset(0, 0, -.5F));
        root.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        float top = inner ? -4 : -8, height = inner ? 2 : 6;
        root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(16, 16)
                .addBox(-4, top, -2, 8, height, .12F, inflate)
                .addBox(-4, top, -2, .12F, height, 4, inflate)
                .addBox(3.88F, top, -2, .12F, height, 4, inflate)
                .addBox(-4, top, -2, 8, .12F, 4, inflate), PartPose.offset(0, 0, -.5F));
        for (String arm : List.of("right_arm", "left_arm")) root.addOrReplaceChild(arm, CubeListBuilder.create(), PartPose.ZERO);
        for (boolean left : new boolean[]{false, true}) root.addOrReplaceChild(left ? "left_leg" : "right_leg", CubeListBuilder.create().texOffs(0, 16)
                .addBox(left ? 1.5F : -3.5F, -2, 2, 2, 2, 2, inflate).addBox(left ? 1.5F : -3.5F, -2, -5, 2, 2, 2, inflate), PartPose.ZERO);
        var result = new HumanoidModel<AbstractClientPlayer>(LayerDefinition.create(mesh, 64, 32).bakeRoot());
        result.young = false;
        result.head.zScale = 1.625F; result.body.zScale = 3.25F;
        return result;
    }
    private record Parent(HumanoidModel<AbstractClientPlayer> getModel) implements RenderLayerParent<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>> {
        @Override public ResourceLocation getTextureLocation(AbstractClientPlayer player) { return player.getSkin().texture(); }
    }
    private static final class ArmorLayer extends HumanoidArmorLayer<AbstractClientPlayer, HumanoidModel<AbstractClientPlayer>, HumanoidModel<AbstractClientPlayer>> {
        ArmorLayer(Minecraft mc) { super(new Parent(model(false)), model(true), model(false), mc.getModelManager()); }
        @Override protected net.minecraft.client.model.Model getArmorModelHook(AbstractClientPlayer entity, ItemStack stack, EquipmentSlot slot, HumanoidModel<AbstractClientPlayer> model) {
            return model;
        }
    }
}
