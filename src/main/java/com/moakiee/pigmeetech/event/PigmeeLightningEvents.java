package com.moakiee.pigmeetech.event;

import com.moakiee.pigmeetech.lightning.RainbowPigmeeTransformation;
import com.moakiee.pigmeetech.logic.research.ResearchRitualService;
import com.moakiee.pigmeetech.logic.world.EasterEggAudience;
import com.moakiee.pigmeetech.network.EasterEggPacket;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = com.moakiee.pigmeetech.PigmeeTech.MODID)
public final class PigmeeLightningEvents {
    private static final ResourceLocation FUMO_BLOCK_ID =
            ResourceLocation.fromNamespaceAndPath("appliedcreate", "whichball_skin_doll");
    private static final int EASTER_EGG_SEARCH_RADIUS = 3;

    @SubscribeEvent
    public static void onIonizerLightning(com.moakiee.ae2lt.api.event.IonizerLightningEvent event) {
        ResearchRitualService.markRitualLightning(event.lightning(), event.ionizerPos());
    }

    @SubscribeEvent
    public static void onLightning(com.moakiee.ae2lt.api.event.LightningTransformEvent event) {
        RainbowPigmeeTransformation.handleLightning(event.level(), event.lightning());
        ResearchRitualService.handleLightning(event.level(), event.lightning());
        checkEasterEgg(event.level(), event.lightning());
    }

    private static void checkEasterEgg(ServerLevel level, LightningBolt lightningBolt) {
        var fumoOpt = BuiltInRegistries.BLOCK.getOptional(FUMO_BLOCK_ID);
        if (fumoOpt.isEmpty()) {
            return;
        }
        Block fumoBlock = fumoOpt.get();

        BlockPos center = BlockPos.containing(lightningBolt.position());
        for (BlockPos pos :
                BlockPos.betweenClosed(
                        center.offset(-EASTER_EGG_SEARCH_RADIUS, -1, -EASTER_EGG_SEARCH_RADIUS),
                        center.offset(EASTER_EGG_SEARCH_RADIUS, 2, EASTER_EGG_SEARCH_RADIUS))) {
            if (level.getBlockState(pos).is(fumoBlock)) {
                var source = GlobalPos.of(level.dimension(), pos.immutable());
                for (ServerPlayer player : level.players()) {
                    if (EasterEggAudience.includes(
                            source, player.level().dimension(), player.position())) {
                        PacketDistributor.sendToPlayer(player, new EasterEggPacket(source));
                    }
                }
                return;
            }
        }
    }
}
