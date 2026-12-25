package dev.trashpanda.fromashes.client;

import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.core.ServerSettings;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientConfigurationNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

/** On a server its settings count, not the player's own. In a world of one's own both are the same. */
final class ServerSettingsClient {
	private ServerSettingsClient() {
	}

	static void register() {
		ClientConfigurationNetworking.registerGlobalReceiver(ServerSettings.Told.TYPE, (told, context) -> {
			if (context.client().getSingleplayerServer() == null) {
				AshesConfig.follow(told.settings());
			}
		});
		ClientConfigurationConnectionEvents.DISCONNECT.register((handler, client) -> AshesConfig.followNobody());
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> AshesConfig.followNobody());
	}
}
