package com.moakiee.pigmeetech.network;


@net.neoforged.fml.common.EventBusSubscriber(
        modid = com.moakiee.pigmeetech.PigmeeTech.MODID,
        bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD)
public final class PigmeeNetwork {
    @net.neoforged.bus.api.SubscribeEvent
    public static void register(
            net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(PigmeeAccountSyncPacket.TYPE, PigmeeAccountSyncPacket.STREAM_CODEC,
                PigmeeAccountSyncPacket::handle);
        if (com.moakiee.pigmeetech.integration.PigmeeCompat.hasLightningTech()) registrar.playToClient(
                EasterEggPacket.TYPE, EasterEggPacket.STREAM_CODEC, EasterEggPacket::handle);
        registrar.playToClient(
                PigmeeAssemblerAnimationPacket.TYPE,
                PigmeeAssemblerAnimationPacket.STREAM_CODEC,
                PigmeeAssemblerAnimationPacket::handle);
        if (com.moakiee.pigmeetech.integration.PigmeeCompat.hasLightningTech()) registrar.playToClient(
                RitualItemBurstPacket.TYPE,
                RitualItemBurstPacket.STREAM_CODEC,
                RitualItemBurstPacket::handle);
    }
}
