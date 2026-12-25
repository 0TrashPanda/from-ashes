package dev.trashpanda.fromashes.client.weather;

import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.weather.SentRainLand;
import dev.trashpanda.fromashes.weather.Sky;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** The sky of one player. Vanilla has one rain level for the world, and everything it draws and plays uses that. Here it is the rain at the camera. */
public final class WeatherClient {
	private static final Sky HERE = new Sky();

	private WeatherClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SentRainLand.Tile.TYPE, (tile, context) -> {
			if (context.client().level != null) {
				LocalWeather.learn(context.client().level, tile);
			}
		});
		ClientTickEvents.START_LEVEL_TICK.register(WeatherClient::tick);
	}

	/** The sky over the camera, as of this tick. */
	public static Sky here() {
		return HERE;
	}

	private static void tick(final ClientLevel level) {
		if (!LocalWeather.isLocal(level)) {
			return;
		}

		Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
		LocalWeather.sky(level, camera.x, camera.z, HERE);
		level.setRainLevel(HERE.rain);
		level.setThunderLevel(HERE.thunder);
	}
}
