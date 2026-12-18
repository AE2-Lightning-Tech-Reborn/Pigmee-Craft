package com.moakiee.pigmeecraft.client.render;

import com.moakiee.pigmeecraft.PigmeeCraft;
import com.moakiee.pigmeecraft.blockentity.FumoBlockEntity;
import com.moakiee.pigmeecraft.item.PigmeeEquipment;
import com.moakiee.pigmeecraft.registry.PigmeeFumos;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

@EventBusSubscriber(modid = PigmeeCraft.MODID, value = Dist.CLIENT)
public final class RainbowPigmeeColors {
    private RainbowPigmeeColors() {}
    public static int currentColor() { return 0xFF000000 | Mth.hsvToRgb((float) (animationTicks() % 240 / 240), .65F, 1); }
    static double animationTicks() {
        var minecraft = Minecraft.getInstance();
        return minecraft.level == null ? 0 : minecraft.level.getGameTime() % 24000L + minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }
    public static int sheepColor() {
        double ticks = animationTicks(); int index = (int) (ticks / 25);
        return ARGB.srgbLerp((float) (ticks % 25 / 25), brighten(DyeColor.byId(index % 16).getTextureDiffuseColor()), brighten(DyeColor.byId((index + 1) % 16).getTextureDiffuseColor()));
    }
    private static int brighten(int color) {
        int r = color >> 16 & 255, g = color >> 8 & 255, b = color & 255;
        float scale = 255F / Math.max(1, Math.max(r, Math.max(g, b)));
        return ARGB.color(255, Math.round(48 + r * scale * 207/255), Math.round(48 + g * scale * 207/255), Math.round(48 + b * scale * 207/255));
    }
    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.BlockTintSources event) {
        event.register(List.of(state -> currentColor()), PigmeeFumos.RAINBOW_PIGMEE_FUMO.get());
        event.register(List.of(new BlockTintSource() {
            @Override public int color(BlockState state) { return -1; }
            @Override public int colorInWorld(BlockState state, BlockAndTintGetter level, BlockPos pos) {
                return level.getBlockEntity(pos) instanceof FumoBlockEntity fumo && PigmeeEquipment.matchesRainbowName(fumo.getCustomName()) ? sheepColor() : -1;
            }
        }), PigmeeFumos.PIGMEE_FUMO.get());
    }
}
