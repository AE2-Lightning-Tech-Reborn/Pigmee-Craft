package com.moakiee.pigmeecraft.mixin.cataclysm.client;

import com.github.L_Ender.cataclysm.client.model.entity.Netherite_Ministrosity_Model;
import com.github.L_Ender.cataclysm.client.render.entity.Netherite_Ministrosity_Renderer;
import com.github.L_Ender.cataclysm.entity.Pet.Netherite_Ministrosity_Entity;
import com.moakiee.pigmeecraft.integration.cataclysm.client.CataclysmPetPigmeeLayer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Netherite_Ministrosity_Renderer.class)
public abstract class NetheriteMinistrosityRendererMixin
        extends MobRenderer<Netherite_Ministrosity_Entity, Netherite_Ministrosity_Model> {
    protected NetheriteMinistrosityRendererMixin(
            EntityRendererProvider.Context context, Netherite_Ministrosity_Model model, float shadowRadius) {
        super(context, model, shadowRadius);
    }

    @Inject(method = "<init>", at = @At("TAIL"))
    private void pigmeecraft$addHeadPigmeeLayer(EntityRendererProvider.Context context, CallbackInfo ci) {
        this.addLayer(new CataclysmPetPigmeeLayer<>(this));
    }
}
