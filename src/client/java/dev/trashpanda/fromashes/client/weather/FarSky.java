package dev.trashpanda.fromashes.client.weather;

import dev.trashpanda.fromashes.weather.LocalWeather;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Keeps the map of the sky around the player up to date. Once a second a new one is made beside the game, and the picture glides from one to the next. */
public final class FarSky {
	private static final int EVERY = 20;
	private static final long NEVER = Long.MIN_VALUE;

	/** Of its own, because the game's workers are busy for seconds while new land is made. */
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "From Ashes sky");
		thread.setDaemon(true);
		thread.setPriority(Thread.NORM_PRIORITY - 1);
		return thread;
	});

	private record Made(ClientLevel level, SkyMap map, CloudBody body) {
	}

	private static volatile @Nullable Made made;
	private static volatile boolean busy;
	private static @Nullable ClientLevel level;
	private static @Nullable SkyMap before;
	private static @Nullable SkyMap now;
	private static @Nullable SkyMap shown;
	private static @Nullable CloudBody body;
	private static long since;
	private static int count;
	private static long asked = NEVER;
	private static double driftX;
	private static double driftZ;
	private static double lastDriftX;
	private static double lastDriftZ;

	private FarSky() {
	}

	/** How far the clouds have closed. There is no gap where it rains. */
	static float closed(final SkyMap.Spot spot) {
		return smooth(Math.max((spot.rain - 0.03F) / 0.2F, (spot.cover - 0.66F) / 0.3F));
	}

	/** How bright the underside of the clouds is. They darken when they close up, and more when it rains out of them. */
	static float shade(final SkyMap.Spot spot) {
		return shade(spot, 0.0F);
	}

	/** @param patches makes a place darker or brighter, but only where it rains */
	static float shade(final SkyMap.Spot spot, final float patches) {
		return 0.74F - 0.1F * smooth((spot.cover - 0.5F) / 0.5F) - 0.21F * smooth(spot.rain * (1.0F + patches) / 0.7F) - 0.1F * spot.thunder;
	}

	static float smooth(final float value) {
		float t = Math.clamp(value, 0.0F, 1.0F);
		return t * t * (3.0F - 2.0F * t);
	}

	static void tick(final ClientLevel current) {
		if (level != current) {
			level = current;
			before = now = shown = null;
			body = null;
			CloudDrawing.clear();
			asked = NEVER;
		}

		if (!LocalWeather.isLocal(current)) {
			before = now = shown = null;
			body = null;
			return;
		}

		lastDriftX = driftX;
		lastDriftZ = driftZ;
		driftX += 0.12 * WeatherClient.here().windX;
		driftZ += 0.12 * WeatherClient.here().windZ;
		long time = current.getGameTime();
		Made ready = made;
		if (ready != null) {
			made = null;
			if (ready.level == current) {
				before = now == null ? ready.map : now;
				now = ready.map;
				body = ready.body;
				since = time;
				count++;
			}
		}

		if (now != null) {
			float progress = Math.clamp((time - since) / (float) EVERY, 0.0F, 1.0F);
			shown = progress < 1.0F ? new SkyMap(before, now, progress) : now;
		}

		if (!busy && (asked == NEVER || time - asked >= EVERY || time < asked)) {
			asked = time;
			make(current, time);
		}
	}

	private static void make(final ClientLevel current, final long time) {
		busy = true;
		Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
		LocalWeather.View view = LocalWeather.view(current);
		double carriedX = driftX;
		double carriedZ = driftZ;
		boolean pack = ShaderPacks.inUse();
		WORKER.execute(() -> {
			try {
				SkyMap map = new SkyMap(view, camera.x, camera.z);
				made = new Made(current, map, new CloudBody(map, camera.x, camera.y, camera.z, carriedX, carriedZ, time, pack));
			} finally {
				busy = false;
			}
		});
	}

	static int made() {
		return count;
	}

	/** Whether there is a sky of ours to draw. */
	static boolean isThere() {
		return shown != null;
	}

	/** The sky of this tick. */
	static @Nullable SkyMap shown() {
		return shown;
	}

	/** All clouds, or null while there are none yet. */
	static @Nullable CloudBody body() {
		return body;
	}

	public static double driftX(final float partialTicks) {
		return Mth.lerp((double) partialTicks, lastDriftX, driftX);
	}

	public static double driftZ(final float partialTicks) {
		return Mth.lerp((double) partialTicks, lastDriftZ, driftZ);
	}
}
