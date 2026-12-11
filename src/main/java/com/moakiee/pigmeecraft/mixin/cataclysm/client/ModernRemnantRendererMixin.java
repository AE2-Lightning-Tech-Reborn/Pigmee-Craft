package com.moakiee.pigmeecraft.mixin.cataclysm.client;

import com.github.L_Ender.cataclysm.client.model.entity.Modern_Remnant_Model;
import com.github.L_Ender.cataclysm.client.render.entity.Modern_Remnant_Renderer;
import com.github.L_Ender.cataclysm.entity.Pet.Modern_Remnant_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.client.CataclysmPetPigmeeLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Modern_Remnant_Renderer.class)
public abstract class ModernRemnantRendererMixin
        extends MobRenderer<Modern_Remnant_Entity, Modern_Remnant_Model> {
    protected ModernRemnantRendererMixin(
            EntityRendererProvider.Context context, Modern_Remnant_Model model, float shadowRadius) {
        super(context, model, shadowRadius);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void pigmeecraft$addHeadPigmeeLayer(EntityRendererProvider.Context context, CallbackInfo ci) {
        this.addLayer(new CataclysmPetPigmeeLayer<>(this));
    }
}
