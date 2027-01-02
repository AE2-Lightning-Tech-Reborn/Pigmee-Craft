package com.moakiee.pigmeecraft.network;


@net.neoforged.fml.common.EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD)
public final class PigmeeNetwork {
    @net.neoforged.bus.api.SubscribeEvent
    public static void register(
            net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        com.moakiee.pigmeecraft.story.StoryPackets.register(registrar);
        registrar.playToClient(PigmeeAccountSyncPacket.TYPE, PigmeeAccountSyncPacket.STREAM_CODEC,
                PigmeeAccountSyncPacket::handle);
        event.registrar("pigmee-dimension-2").playToServer(PigmeeDimensionActionPacket.TYPE,
                PigmeeDimensionActionPacket.STREAM_CODEC,
                PigmeeDimensionActionPacket::handle);
        registrar.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeRemoteViewPacket.TYPE,
                com.moakiee.pigmeecraft.workstation.PigmeeRemoteViewPacket.STREAM_CODEC,
                com.moakiee.pigmeecraft.workstation.PigmeeRemoteViewPacket::handle);
        registrar.playToServer(com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket.TYPE,
                com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket.STREAM_CODEC,
                com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket::handle);
        registrar.playToServer(com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket.TYPE,
                com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket.STREAM_CODEC,
                com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket::handle);
        event.registrar("pigmee-control-3").playToClient(com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket.TYPE,
                com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket.STREAM_CODEC,
                com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket::handle);
        registrar.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket.TYPE,
                com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket.STREAM_CODEC,
                com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket::handle);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2Integration.network(registrar);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) registrar.playToClient(
                RitualItemBurstPacket.TYPE,
                RitualItemBurstPacket.STREAM_CODEC,
                RitualItemBurstPacket::handle);
    }
}
