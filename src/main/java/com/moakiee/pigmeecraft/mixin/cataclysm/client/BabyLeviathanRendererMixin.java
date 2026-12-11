package com.moakiee.pigmeecraft.mixin.cataclysm.client;

import com.github.L_Ender.cataclysm.client.model.entity.The_Baby_Leviathan_Model;
import com.github.L_Ender.cataclysm.client.render.entity.The_Baby_Leviathan_Renderer;
import com.github.L_Ender.cataclysm.entity.Pet.The_Baby_Leviathan_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.client.CataclysmPetPigmeeLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(The_Baby_Leviathan_Renderer.class)
public abstract class BabyLeviathanRendererMixin
        extends MobRenderer<The_Baby_Leviathan_Entity, The_Baby_Leviathan_Model> {
    protected BabyLeviathanRendererMixin(
            EntityRendererProvider.Context context, The_Baby_Leviathan_Model model, float shadowRadius) {
        super(context, model, shadowRadius);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void pigmeecraft$addHeadPigmeeLayer(EntityRendererProvider.Context context, CallbackInfo ci) {
        this.addLayer(new CataclysmPetPigmeeLayer<>(this));
    }
}
