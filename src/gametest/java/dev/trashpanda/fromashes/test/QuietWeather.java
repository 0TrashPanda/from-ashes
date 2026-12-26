package dev.trashpanda.fromashes.test;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.world.level.gamerules.GameRules;

/** In the world of the tests it only rains when a test asks for it. Otherwise a shower could drift over a fire that has to burn. */
public final class QuietWeather implements ModInitializer {
	@Override
	public void onInitialize() {
		ServerLifecycleEvents.SERVER_STARTED.register(server -> {
			if (server instanceof GameTestServer) {
				server.overworld().getGameRules().set(GameRules.ADVANCE_WEATHER, false, server);
			}
		});
	}
}
