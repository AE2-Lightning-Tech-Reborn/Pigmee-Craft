package com.moakiee.pigmeecraft.network;


@net.neoforged.fml.common.EventBusSubscriber(
        modid = com.moakiee.pigmeecraft.PigmeeCraft.MODID,
        bus = net.neoforged.fml.common.EventBusSubscriber.Bus.MOD)
public final class PigmeeNetwork {
    @net.neoforged.bus.api.SubscribeEvent
    public static void register(
            net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1");
        registrar.playToClient(PigmeeAccountSyncPacket.TYPE, PigmeeAccountSyncPacket.STREAM_CODEC,
                PigmeeAccountSyncPacket::handle);
        registrar.playToServer(PigmeeDimensionActionPacket.TYPE, PigmeeDimensionActionPacket.STREAM_CODEC,
                PigmeeDimensionActionPacket::handle);
        if (com.moakiee.pigmeecraft.config.PigmeeWorkstationStartup.enabled()) {
            var commands = event.registrar("pigmee-commands-1");
            commands.playToServer(com.moakiee.pigmeecraft.workstation.PigmeeCommandPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeCommandPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeCommandPacket::handle);
            commands.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeCommandReplyPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeCommandReplyPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeCommandReplyPacket::handle);
            event.registrar("pigmee-snapshot-1").playToClient(com.moakiee.pigmeecraft.workstation.PigmeeSnapshotPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeSnapshotPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeSnapshotPacket::handle);
            registrar.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeRemoteViewPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeRemoteViewPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeRemoteViewPacket::handle);
            var dimension = event.registrar("pigmee-dimension-1").optional();
            dimension.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeDimensionViewPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeDimensionViewPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeDimensionViewPacket::handle);
            dimension.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeDimensionFramePacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeDimensionFramePacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeDimensionFramePacket::handle);
            event.registrar("pigmee-actions-4").playToServer(com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeControlActionPacket::handle);
            var menus = event.registrar("pigmee-menu-3");
            menus.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeMenuReplyPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeMenuReplyPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeMenuReplyPacket::handle);
            menus.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeMenuStatePacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeMenuStatePacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeMenuStatePacket::handle);
            menus.playToServer(com.moakiee.pigmeecraft.workstation.PigmeeMenuClickPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeMenuClickPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeMenuClickPacket::handle);
            registrar.playToServer(com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeControlInputPacket::handle);
            event.registrar("pigmee-ready-1").playToServer(com.moakiee.pigmeecraft.workstation.PigmeeControlReadyPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeControlReadyPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeControlReadyPacket::handle);
            event.registrar("pigmee-control-6").playToClient(com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeControlStatePacket::handle);
            registrar.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeIdentityPacket::handle);
            var overview = event.registrar("pigmee-overview-1");
            overview.playToClient(com.moakiee.pigmeecraft.workstation.PigmeeOverviewPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeOverviewPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeOverviewPacket::handle);
            overview.playToServer(com.moakiee.pigmeecraft.workstation.PigmeeOverviewActionPacket.TYPE,
                    com.moakiee.pigmeecraft.workstation.PigmeeOverviewActionPacket.STREAM_CODEC,
                    com.moakiee.pigmeecraft.workstation.PigmeeOverviewActionPacket::handle);
        }
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasAe2())
            com.moakiee.pigmeecraft.integration.ae2.Ae2Integration.network(registrar);
        if (com.moakiee.pigmeecraft.integration.PigmeeCompat.hasLightningTech()) registrar.playToClient(
                RitualItemBurstPacket.TYPE,
                RitualItemBurstPacket.STREAM_CODEC,
                RitualItemBurstPacket::handle);
    }
}
