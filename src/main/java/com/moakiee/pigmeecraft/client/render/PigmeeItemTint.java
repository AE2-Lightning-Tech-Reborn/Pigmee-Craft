package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public record PigmeeItemTint(String kind, int index) implements ItemTintSource {
    public static final MapCodec<PigmeeItemTint> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Codec.STRING.fieldOf("kind").forGetter(PigmeeItemTint::kind), Codec.INT.optionalFieldOf("index", 0).forGetter(PigmeeItemTint::index)).apply(instance, PigmeeItemTint::new));
    @Override public MapCodec<PigmeeItemTint> type() { return CODEC; }
    @Override public int calculate(ItemStack stack, ClientLevel level, LivingEntity owner) {
        return switch (kind) {
            case "rainbow" -> RainbowPigmeeColors.currentColor();
            case "named" -> PigmeeEquipment.matchesRainbowName(stack.get(DataComponents.CUSTOM_NAME)) ? RainbowPigmeeColors.sheepColor() : -1;
            case "advanced_storage" -> index == 0 ? 0xFFFFCC88 : com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.cellColor(stack, index);
            case "storage" -> com.moakiee.pigmeecraft.integration.ae2.Ae2ClientIntegration.cellColor(stack, index);
            default -> -1;
        };
    }
    @SubscribeEvent public static void register(RegisterColorHandlersEvent.ItemTintSources event) { event.register(PigmeeCraft.id("dynamic"), CODEC); }
}
