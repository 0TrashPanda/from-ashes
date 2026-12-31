package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.client.weather.WeatherClient;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.weather.Sky;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.levelgen.Heightmap;
import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Looks at clouds from the ground, from the side, from inside and from above. Searches the first years of a world for the wanted sky, at any
 * place some kilometres around. {@code ASHES_SCENES} picks scenes by name, {@code ASHES_TRANSPARENCY} turns improved transparency on.
 */
public class CloudScreenshots implements FabricClientGameTest {
	private static final int DAY = 24_000;
	private static final int YEAR = 48 * DAY;
	private static final int SPRING = 0;
	private static final int SUMMER = 1;
	private static final int AUTUMN = 2;
	private static final int WINTER = 3;
	/** Heights below this mean: so many blocks above the ground. */
	private static final double FROM_GROUND = 60.0;

	/** {@code ASHES_VANILLA_WEATHER} shows the same places with the weather of the game. */
	private static final boolean VANILLA = System.getenv("ASHES_VANILLA_WEATHER") != null;

	/** How far the high mountains are from the valley that everything is looked at from with Distant Horizons. */
	private static final int MOUNTAINS = Integer.parseInt(System.getenv().getOrDefault("ASHES_MOUNTAINS", "1600"));

	private double[] valley;

	private record Found(long time, double x, double z, float yaw) {
	}

	/** The sky around one place at one moment. */
	private record Looks(LocalWeather.View view, double x, double z, double dirX, double dirZ) {
		/** So many blocks ahead and to the right. */
		Sky at(final double ahead, final double aside) {
			Sky sky = new Sky();
			this.view.at(this.x + ahead * this.dirX - aside * this.dirZ, this.z + ahead * this.dirZ + aside * this.dirX, sky);
			return sky;
		}

		float ground(final double ahead) {
			return this.view.ground(this.x + ahead * this.dirX, this.z + ahead * this.dirZ);
		}
	}

	@FunctionalInterface
	private interface Scene {
		/** How well this moment fits. Below 0 it does not at all. */
		double fits(Looks looks);
	}

	@FunctionalInterface
	private interface Height {
		double of(Looks looks);
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		context.runOnClient(client -> {
			client.options.renderDistance().set(12);
			client.options.cloudStatus().set(CloudStatus.FANCY);
			if (System.getenv("ASHES_TRANSPARENCY") != null) {
				client.options.improvedTransparency().set(true);
			}
		});
		context.getInput().resizeWindow(1280, 720);
		AshesConfig.get().localWeather = !VANILLA;
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamemode spectator @a");
			context.waitTicks(200);
			context.getInput().pressKey(InputConstants.KEY_F1);

			if (FabricLoader.getInstance().isModLoaded("distanthorizons")) {
				this.valley = this.settle(context, server);
			}

			Scene alone = looks -> looks.at(0, 0).cover > 0.45F ? -1.0 : looks.at(1_000, 0).rain - 0.5 - Math.max(looks.at(1_000, 900).rain, looks.at(1_000, -900).rain);
			this.scene(context, server, "fair_from_ground", SUMMER, 5_000, 9_000, -12.0F, looks -> 2.0, looks -> 0.3 - Math.abs(looks.at(0, 0).cover - 0.4) - looks.at(900, 0).rain);
			this.scene(context, server, "fair_from_above", SUMMER, 5_000, 9_000, 22.0F, looks -> looks.at(0, 0).cloudTop() + 70, looks -> 0.3 - Math.abs(looks.at(0, 0).cover - 0.4) - looks.at(900, 0).rain);
			this.scene(context, server, "overcast_from_ground", AUTUMN, 5_000, 9_000, -10.0F, looks -> 2.0, looks -> looks.at(0, 0).rain > 0.0F ? -1.0 : looks.at(0, 0).cover - 0.8);
			this.scene(context, server, "shower_from_ground", SUMMER, 6_000, 9_500, -10.0F, looks -> 25.0, alone);
			this.scene(context, server, "shower_from_side", SUMMER, 6_000, 9_500, 2.0F, looks -> 0.6 * looks.at(1_000, 0).cloudBase() + 0.4 * looks.at(1_000, 0).cloudTop(), alone);
			this.scene(context, server, "shower_from_above", SUMMER, 6_000, 9_500, 14.0F, looks -> looks.at(1_000, 0).cloudTop() + 90, alone);
			this.scene(context, server, "close_from_side", SUMMER, 6_000, 9_500, 4.0F, looks -> 0.6 * looks.at(700, 0).cloudBase() + 0.4 * looks.at(700, 0).cloudTop(),
				looks -> looks.at(0, 0).rain > 0.0F || looks.at(0, 0).cover > 0.6F ? -1.0 : looks.at(300, 0).rain + looks.at(700, 0).rain - 0.8);
			this.scene(context, server, "straight_from_below", SUMMER, 6_000, 9_500, -90.0F, looks -> 40.0, looks -> looks.at(0, 0).rain - looks.at(500, 0).rain - looks.at(-500, 0).rain);
			this.scene(context, server, "sunset", AUTUMN, 12_300, 13_000, -3.0F, looks -> 25.0, looks -> looks.dirX > -0.9 ? -1.0 : looks.at(0, 0).rain > 0.0F ? -1.0 : looks.at(1_300, 0).rain + 0.3 - Math.abs(looks.at(0, 0).cover - 0.4));
			this.scene(context, server, "sunset_lit", AUTUMN, 12_300, 13_000, 2.0F, looks -> 0.6 * looks.at(1_000, 0).cloudBase() + 0.4 * looks.at(1_000, 0).cloudTop(), looks -> looks.dirX < 0.7 ? -1.0 : alone.fits(looks));
			this.scene(context, server, "sunrise", SUMMER, 23_200, 23_800, -3.0F, looks -> 25.0, looks -> looks.dirX < 0.9 ? -1.0 : 0.4 - Math.abs(looks.at(0, 0).cover - 0.5) - looks.at(0, 0).rain);
			this.scene(context, server, "night", SUMMER, 17_000, 19_000, -10.0F, looks -> 25.0, looks -> looks.at(0, 0).rain > 0.0F || looks.ground(0) > looks.at(0, 0).cloudBase() - 80.0F ? -1.0 : looks.at(1_100, 0).rain + 0.3 - Math.abs(looks.at(0, 0).cover - 0.4));
			Scene storm = looks -> looks.at(0, 0).rain > 0.05F ? -1.0 : looks.at(1_300, 0).thunder - 0.5 - looks.at(500, 0).rain;
			this.scene(context, server, "thunder_from_ground", SUMMER, 6_000, 10_000, -6.0F, looks -> 25.0, storm);
			this.scene(context, server, "thunder_from_side", SUMMER, 6_000, 10_000, 0.0F, looks -> 0.6 * looks.at(1_300, 0).cloudBase() + 0.4 * looks.at(1_300, 0).cloudTop(), storm);
			Scene rainy = looks -> looks.at(0, 0).thunder > 0.1F ? -1.0 : looks.at(0, 0).rain - 0.6;
			this.scene(context, server, "rain_under", AUTUMN, 5_000, 9_000, -8.0F, looks -> 20.0, looks -> looks.at(700, 0).rain < 0.4F ? -1.0 : rainy.fits(looks));
			this.scene(context, server, "rain_below_the_cloud", AUTUMN, 5_000, 9_000, 0.0F, looks -> looks.at(0, 0).cloudBase() - 30, rainy);
			this.scene(context, server, "rain_inside", AUTUMN, 5_000, 9_000, 0.0F, looks -> looks.at(0, 0).cloudBase() + 25, rainy);
			this.scene(context, server, "rain_above", AUTUMN, 5_000, 9_000, 18.0F, looks -> looks.at(0, 0).cloudTop() + 50, rainy);
			this.scene(context, server, "snow_from_ground", WINTER, 5_000, 8_000, -5.0F, looks -> 20.0, looks -> looks.at(0, 0).cover > 0.6F ? -1.0 : looks.at(600, 0).rain - 0.45);
			this.scene(context, server, "snow_under", WINTER, 5_000, 8_000, -5.0F, looks -> 2.0, rainy);
			// A mountain that stands out above the rain around it.
			this.scene(context, server, "mountain_top", AUTUMN, 5_000, 9_000, 10.0F, looks -> 12.0, looks -> looks.at(500, 0).rain < 0.4F ? -1.0 : looks.ground(0) - looks.at(0, 0).cloudBase() + 150.0 - Math.max(0.0, looks.ground(500) - 150.0) * 0.5);
			// The clouds behind it must not cover it.
			this.scene(context, server, "far_mountain", SUMMER, 5_000, 9_000, -4.0F, looks -> 0.5 * looks.at(0, 0).cloudBase() + 0.5 * looks.ground(0), looks -> {
				float over = looks.ground(MOUNTAINS) - looks.at(MOUNTAINS, 0).cloudBase();
				return over < -20.0 || looks.at(0, 0).cover > 0.6F ? -1.0 : 1.0 + over / 60.0 + looks.at(MOUNTAINS + 200, 0).cover + looks.at(MOUNTAINS + 400, 0).cover + looks.at(MOUNTAINS + 300, 300).cover + looks.at(MOUNTAINS + 300, -300).cover;
			});
			Scene misty = looks -> looks.at(0, 0).mist + looks.at(150, 0).mist + looks.at(400, 0).mist - 1.2 - looks.at(0, 0).cover - Math.abs(looks.ground(0) - looks.ground(150)) / 40.0 - Math.abs(looks.ground(0) - looks.ground(400)) / 40.0;
			this.scene(context, server, "mist_at_dawn", SPRING, 23_700, 23_900, 0.0F, looks -> 3.0, misty);
			this.scene(context, server, "mist_from_ground", SPRING, 24_100, 24_500, 0.0F, looks -> 3.0, misty);
			this.scene(context, server, "mist_from_above", SPRING, 24_100, 24_500, 12.0F, looks -> 30.0, misty);
			// A shower on its way: the same view all along.
			Scene comes = looks -> looks.at(0, 0).rain > 0.0F ? -1.0 : looks.at(900, 0).rain - 0.4 + looks.at(900, 0).windX * -looks.dirX + looks.at(900, 0).windZ * -looks.dirZ;
			this.scene(context, server, "series", SUMMER, 6_000, 8_000, -10.0F, looks -> 20.0, comes);
			if (System.getenv("ASHES_TIMING") != null) {
				this.time(context, server);
			}
		}
	}

	/** A single step of the series is picked as series_2. */
	private static boolean wanted(final String name) {
		String only = System.getenv("ASHES_SCENES");
		if (only == null) {
			return true;
		}

		for (String part : only.split(",")) {
			if (name.startsWith(part) || name.equals("series") && part.startsWith(name)) {
				return true;
			}
		}

		return false;
	}

	private void scene(final ClientGameTestContext context, final TestServerContext server, final String name, final int season, final int from, final int until, final float pitch, final Height height,
		final Scene scene) {
		if (!wanted(name)) {
			return;
		}

		double[] valley = this.valley;
		Found before = this.before(name);
		Found found = before != null ? before : server.computeOnServer(minecraft -> search(minecraft.overworld(), season, from, until, scene, valley));
		if (found == null) {
			Ashes.LOGGER.warn("No sky for {}", name);
			return;
		}

		Ashes.LOGGER.info("PLACE {}={} {} {} {}", name, found.time, found.x, found.z, found.yaw);
		boolean flashes = name.contains("thunder");
		boolean series = name.equals("series");
		for (int step = 0; step < (series ? 10 : 1); step++) {
			if (series && !wanted("series_" + step)) {
				continue;
			}

			long time = found.time + step * 700L;
			this.look(context, server, name, found, time, pitch, height);
			for (int shot = 0; shot < (flashes ? 3 : 1); shot++) {
				if (flashes) {
					context.waitFor(client -> !WeatherClient.flashesFarAway(), 1_200);
					context.waitFor(client -> WeatherClient.flashesFarAway(), 1_200);
					context.waitTick();
				}

				context.takeScreenshot(TestScreenshotOptions.of("cloud_" + name + (flashes ? "_" + shot : series ? "_" + step : "")).disableCounterPrefix());
			}
		}
	}

	/** To compare two versions from the same places, {@code ASHES_PLACES} names a file with the lines that the other one has logged after PLACE. */
	private @Nullable Found before(final String name) {
		String file = System.getenv("ASHES_PLACES");
		if (file == null) {
			return null;
		}

		Properties places = new Properties();
		try (Reader reader = Files.newBufferedReader(Path.of(file))) {
			places.load(reader);
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}

		String place = places.getProperty(name);
		if (place == null) {
			return null;
		}

		String[] parts = place.split(" ");
		return new Found(Long.parseLong(parts[0]), Double.parseDouble(parts[1]), Double.parseDouble(parts[2]), Float.parseFloat(parts[3]));
	}

	/** The far land takes minutes to come, so with Distant Horizons everything is looked at from one valley close to high mountains. */
	private double[] settle(final ClientGameTestContext context, final TestServerContext server) {
		double[] place = server.computeOnServer(minecraft -> {
			LocalWeather.View view = LocalWeather.view(minecraft.overworld());
			double[] best = {0, 0, 0};
			for (int x = -6_000; x <= 6_000; x += 500) {
				for (int z = -6_000; z <= 6_000; z += 500) {
					float highest = 0.0F;
					for (int side = 0; side < 8; side++) {
						highest = Math.max(highest, view.ground(x + MOUNTAINS * Math.cos(side * Math.PI / 4), z + MOUNTAINS * Math.sin(side * Math.PI / 4)));
					}

					float ground = view.ground(x, z);
					if (ground > 70.0F && ground < 110.0F && highest > best[2]) {
						best = new double[]{x, z, highest};
					}
				}
			}

			return best;
		});
		Ashes.LOGGER.info("The valley is at {} {}, with mountains up to {}", place[0], place[1], place[2]);
		server.runCommand("tp @a " + place[0] + " 220 " + place[1]);
		long until = System.nanoTime() + Integer.parseInt(System.getenv().getOrDefault("ASHES_FAR_WAIT", "100")) * 1_000_000_000L;
		while (System.nanoTime() < until) {
			context.waitTick();
		}

		return place;
	}

	private static Found search(final ServerLevel level, final int season, final int from, final int until, final Scene scene, final double[] valley) {
		Found best = null;
		double most = 0.0;
		for (int day = 0; day < (valley == null ? 36 : 480); day++) {
			for (int time = from; time <= until; time += Math.max(250, (until - from) / 3)) {
				long clock = day / 12 * (long) YEAR + (season * 12L + day % 12) * DAY + time;
				setTime(level, clock);
				LocalWeather.View view = LocalWeather.view(level);
				for (int i = valley == null ? -10 : 0; i <= (valley == null ? 10 : 0); i++) {
					for (int j = valley == null ? -10 : 0; j <= (valley == null ? 10 : 0); j++) {
						double x = valley == null ? i * 500 : valley[0];
						double z = valley == null ? j * 500 : valley[1];
						// The sea shows too little.
						if (view.ground(x, z) < 68.0F) {
							continue;
						}

						for (int side = 0; side < 8; side++) {
							double angle = side * Math.PI / 4;
							double fits = scene.fits(new Looks(view, x, z, Math.cos(angle), Math.sin(angle)));
							if (fits > most) {
								most = fits;
								best = new Found(clock, x, z, (float) Math.toDegrees(angle) - 90.0F);
							}
						}
					}
				}
			}
		}

		return best;
	}

	private void look(final ClientGameTestContext context, final TestServerContext server, final String name, final Found found, final long time, final float pitch, final Height height) {
		server.runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			setTime(level, time - 60);
			double angle = Math.toRadians(found.yaw + 90.0F);
			Looks looks = new Looks(LocalWeather.view(level), found.x, found.z, Math.cos(angle), Math.sin(angle));
			int ground = level.getChunk((int) found.x >> 4, (int) found.z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, (int) found.x & 15, (int) found.z & 15);
			double y = height.of(looks);
			y = y < FROM_GROUND ? Math.max(63, ground) + y + 1 : Math.max(y, ground + 3);
			minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "tp @a " + found.x + " " + y + " " + found.z + " " + found.yaw + " " + pitch);
			Sky sky = looks.at(0, 0);
			Sky ahead = looks.at(1_000, 0);
			Ashes.LOGGER.info("{}: time {} at {} {} {}, ground {}. Here rain {} cover {} thunder {} clouds {} to {}. Ahead rain {} cover {} thunder {} clouds {} to {}", name, time, found.x, y, found.z, ground,
				sky.rain, sky.cover, sky.thunder, sky.cloudBase(), sky.cloudTop(), ahead.rain, ahead.cover, ahead.thunder, ahead.cloudBase(), ahead.cloudTop());
		});
		if (VANILLA) {
			// Which part is ours, and which would be there anyway.
			server.runCommand("weather rain");
		}

		context.waitFor(client -> Math.abs(client.level.getOverworldClockTime() - time) < 400, 6_000);
		// The land around a new place takes its time.
		int chunks = 0;
		for (int waited = 0; waited < 1_200; waited += 30) {
			context.waitTicks(30);
			int now = context.computeOnClient(client -> client.level.getChunkSource().getLoadedChunksCount());
			if (now == chunks) {
				break;
			}

			chunks = now;
		}

		try {
			context.waitFor(client -> client.levelRenderer.hasRenderedAllSections(), 1_200);
		} catch (AssertionError e) {
			Ashes.LOGGER.warn("{}: the land is not complete", name);
		}

		server.runOnServer(minecraft -> setTime(minecraft.overworld(), time - 60));
		if (VANILLA) {
			context.waitTicks(200);
			return;
		}

		int maps = context.computeOnClient(client -> WeatherClient.mapsOfTheSky());
		context.waitFor(client -> WeatherClient.mapsOfTheSky() >= maps + 3, 6_000);
		context.waitTicks(25);
		context.runOnClient(client -> Ashes.LOGGER.info("{} for the player: rain {} of {}, inside {}", name, WeatherClient.rain(), WeatherClient.here().rain, WeatherClient.inside()));
	}

	/** Milliseconds a frame for the sky as it is ordered, as fast as the game can draw. Set ASHES_TIMING to the number of rounds. */
	private void time(final ClientGameTestContext context, final TestServerContext server) {
		context.runOnClient(client -> {
			client.options.enableVsync().set(false);
			client.options.framerateLimit().set(260);
			client.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		});
		int rounds = Integer.parseInt(System.getenv("ASHES_TIMING"));
		server.runCommand("tp @a 0 120 0 0 -10");
		server.runOnServer(minecraft -> setTime(minecraft.overworld(), 30L * DAY + 6_000));
		context.waitTicks(300);
		String[] skies = {"clear", "rain", "thunder"};
		double[] sums = new double[skies.length];
		for (int round = -1; round < rounds; round++) {
			for (int sky = 0; sky < skies.length; sky++) {
				server.runCommand("weather " + skies[sky]);
				context.waitTicks(120);
				for (int look = 0; look < 3; look++) {
					context.waitTicks(20);
					sums[sky] += round < 0 ? 0.0 : 1_000.0 / context.computeOnClient(Minecraft::getFps) / 3.0 / rounds;
				}
			}
		}

		for (int sky = 0; sky < skies.length; sky++) {
			Ashes.LOGGER.info("timing {}: {} ms a frame", skies[sky], sums[sky]);
		}
	}

	private static void setTime(final ServerLevel level, final long time) {
		level.getServer().clockManager().setTotalTicks(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD), time);
		level.environmentAttributes().invalidateTickCache();
	}
}
