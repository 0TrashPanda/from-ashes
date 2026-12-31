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
	private static final CloudBody.Box CLOUD = new CloudBody.Box();
	/** Over how many blocks one comes out of a cloud into the open. */
	private static final float FRINGE = 9.0F;
	private static float ground;
	/** Which part of the rain reaches the eyes. */
	private static float falls = 1.0F;
	private static float inside;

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

	/** The sky of the place where the camera is, as of this tick. It says what falls below the clouds, also when the camera is above them. */
	public static Sky here() {
		return HERE;
	}

	/** The rain at the eyes. None above the clouds. */
	public static float rain() {
		return HERE.rain * falls;
	}

	static float thunder() {
		return HERE.thunder * falls;
	}

	/** How deep the eyes are in a cloud. 0 outside, 1 where nothing can be seen but grey. */
	public static float inside() {
		return FarSky.isThere() ? inside : 0.0F;
	}

	/** For tests: whether there is lightning far away at this moment, about where the player looks. */
	public static boolean flashesFarAway() {
		var camera = Minecraft.getInstance().gameRenderer.mainCamera();
		var ahead = camera.forwardVector();
		for (FarThunder.Flash flash : FarThunder.flashes()) {
			double x = flash.x() - camera.position().x;
			double z = flash.z() - camera.position().z;
			if (x * ahead.x() + z * ahead.z() > 0.8 * Math.hypot(x, z) * Math.hypot(ahead.x(), ahead.z())) {
				return true;
			}
		}

		return false;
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
		// Vanilla makes the rain, its sound, the dark sky and the grey light from these.
		falls = HERE.falls(camera.y);
		level.setRainLevel(rain());
		level.setThunderLevel(thunder());
		inside = inside(level, camera);
		FarThunder.tick(level, camera);
		Wind.tick(level, camera);
	}

	/** Asks for the same shape that is drawn, so the grey ends where the cloud ends. */
	private static float inside(final ClientLevel level, final Vec3 camera) {
		SkyMap map = FarSky.shown();
		if (map == null) {
			return 0.0F;
		}

		SkyMap.Spot spot = new SkyMap.Spot();
		map.at(camera.x, camera.z, spot);
		if (spot.cover <= 0.02F || camera.y < spot.base - 30.0F || camera.y > spot.top + 20.0F) {
			return 0.0F;
		}

		double x = camera.x - FarSky.driftX(1.0F);
		double z = camera.z - FarSky.driftZ(1.0F);
		SkyMap.Spot beside = new SkyMap.Spot();
		CloudBody.bent(map, x, z, FarSky.driftX(1.0F), FarSky.driftZ(1.0F), beside);
		SkyMap.Spot shade = new SkyMap.Spot();
		CloudBody.bentGently(map, x, z, FarSky.driftX(1.0F), FarSky.driftZ(1.0F), shade);
		CloudBody.shape(spot, beside, shade, x, z, 12, level.getGameTime(), CLOUD);
		float deep = (float) Math.min(camera.y - CLOUD.bottom, CLOUD.top - camera.y);
		return FarSky.smooth(deep / Math.min(FRINGE, 0.5F * (CLOUD.top - CLOUD.bottom) + 0.01F));
	}
}
