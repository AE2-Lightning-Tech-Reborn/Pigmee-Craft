package com.moakiee.pigmeecraft.workstation;

/** Supplies the profile cache omitted by GameTestServer, required by native machine ownership. */
final class PigmeeNativeServicesTests {
    static void profileCache(PigmeeServerPlayer actor) {
        var server = actor.server;
        try {
            if (server.getProfileCache() == null) {
                var field = net.minecraft.server.MinecraftServer.class.getDeclaredField("services"); field.setAccessible(true);
                var services = (net.minecraft.server.Services) field.get(server);
                var cache = new net.minecraft.server.players.GameProfileCache(services.profileRepository(),
                        server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("pigmee-profile-cache.json").toFile());
                field.set(server, new net.minecraft.server.Services(services.sessionService(), services.servicesKeySet(), services.profileRepository(), cache));
            }
            server.getProfileCache().add(actor.getGameProfile());
        } catch (ReflectiveOperationException failure) { throw new AssertionError("GameTest native profile cache", failure); }
    }
}
