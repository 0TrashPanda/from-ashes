package dev.trashpanda.fromashes.client.weather;

import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.weather.SentRainLand;
import dev.trashpanda.fromashes.weather.Sky;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.phys.Vec3;

/** The sky of one player. Vanilla has one rain level for the world, and everything it draws and plays uses that. Here it is the rain at the camera. */
public final class WeatherClient {
	/** Blocks to the side for each block that rain falls, in the hardest wind. */
	private static final float LEAN = 0.45F;
	private static final Sky HERE = new Sky();
	private static float ground;

	private WeatherClient() {
	}

	public static void register() {
		ClientPlayNetworking.registerGlobalReceiver(SentRainLand.Tile.TYPE, (tile, context) -> {
			if (context.client().level != null) {
				LocalWeather.learn(context.client().level, tile);
			}
		});
		FarLand.register();
		ClientTickEvents.START_LEVEL_TICK.register(WeatherClient::tick);
		LevelRenderEvents.COLLECT_SUBMITS.register(WeatherSheets::submit);
	}

	/** The sky over the camera, as of this tick. */
	public static Sky here() {
		return HERE;
	}

	/** Whether there is lightning in a storm far away at this moment. */
	public static boolean flashesFarAway() {
		return !FarThunder.flashes().isEmpty();
	}

	/** For tests: how many ticks ago the sky around the player was worked out. */
	public static int mapsOfTheSky() {
		return FarSky.made();
	}

	public static float leanX() {
		return FarSky.isThere() ? LEAN * HERE.windX : 0.0F;
	}

	public static float leanZ() {
		return FarSky.isThere() ? LEAN * HERE.windZ : 0.0F;
	}

	/** How thick the mist is around the eyes. It lies on the ground, so it can be looked over from a hill. */
	public static float mist(final double eyes) {
		return FarSky.isThere() ? HERE.mist * (1.0F - (float) Math.clamp((eyes - ground - 6.0) / 14.0, 0.0, 1.0)) : 0.0F;
	}

	private static void tick(final ClientLevel level) {
		FarSky.tick(level);
		FarLand.hideClouds(FarSky.isThere());
		if (!LocalWeather.isLocal(level)) {
			return;
		}

		Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
		LocalWeather.View view = LocalWeather.view(level);
		view.at(camera.x, camera.z, HERE);
		ground = view.ground(camera.x, camera.z);
		level.setRainLevel(HERE.rain);
		level.setThunderLevel(HERE.thunder);
		FarThunder.tick(level, camera);
		Wind.tick(level, camera);
	}
}
