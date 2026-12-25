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

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Waits for the wanted sky by turning the clock, and looks at it. Also draws maps of the rain over a day. */
public class WeatherScreenshots implements FabricClientGameTest {
	private static final int DAY = 24_000;
	private static final int YEAR = 48 * DAY;
	/** With this seed a front is close to the start then, with rain and showers around. */
	private static final long FRONT = 4_040_750L;

	/** @param yaw where to look, from the south over the west */
	private record Found(long time, double x, double z, float yaw) {
	}

	@FunctionalInterface
	private interface Scene {
		/** How well this moment fits. Below 0 it does not at all. The direction is a unit vector. */
		double fits(Looks looks, double dirX, double dirZ);
	}

	/** The sky around one place at one moment. */
	private record Looks(LocalWeather.View view, double x, double z) {
		Sky at(final double dx, final double dz) {
			Sky sky = new Sky();
			this.view.at(this.x + dx, this.z + dz, sky);
			return sky;
		}
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		// Before the world is there, or the server goes on sending the five chunks that these tests start with.
		context.runOnClient(client -> {
			client.options.renderDistance().set(12);
			client.options.cloudStatus().set(CloudStatus.FANCY);
		});
		// A picture larger than the window has speckles where the chunks meet the land of Distant Horizons.
		context.getInput().resizeWindow(1280, 720);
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

			this.scene(context, server, "clear", 25, -8.0F, 5_000, 9_000, 1, (looks, x, z) -> looks.at(0, 0).cover < 0.15F && looks.at(900 * x, 900 * z).cover < 0.3F ? 1.0 : -1.0);
			this.scene(context, server, "fair", 25, -8.0F, 5_000, 9_000, 1, (looks, x, z) -> 0.3 - Math.abs(looks.at(0, 0).cover - 0.4) - looks.at(900 * x, 900 * z).rain);
			this.scene(context, server, "overcast", 25, -5.0F, 5_000, 9_000, 2, (looks, x, z) -> looks.at(0, 0).rain > 0.0F ? -1.0 : looks.at(0, 0).cover - 0.8);
			this.scene(context, server, "shower_from_outside", 25, -2.0F, 6_000, 9_500, 1, (looks, x, z) -> {
				double side = Math.max(looks.at(700 * x - 600 * z, 700 * z + 600 * x).rain, looks.at(700 * x + 600 * z, 700 * z - 600 * x).rain);
				return looks.at(0, 0).cover > 0.6F ? -1.0 : looks.at(700 * x, 700 * z).rain - side - 0.4;
			});
			this.scene(context, server, "edge_of_the_rain", 25, 0.0F, 5_000, 9_000, 2, (looks, x, z) -> {
				Sky here = looks.at(0, 0);
				return here.rain > 0.12F ? -1.0 : looks.at(170 * x, 170 * z).rain - 0.4 - looks.at(-300 * x, -300 * z).cover * 0.2;
			});
			this.scene(context, server, "front_arrives", 25, -3.0F, 4_000, 9_000, 2, (looks, x, z) -> {
				double wall = 1.0;
				for (int aside = -900; aside <= 900; aside += 300) {
					wall = Math.min(wall, looks.at(1_100 * x - aside * z, 1_100 * z + aside * x).rain);
				}

				return looks.at(0, 0).rain > 0.05F ? -1.0 : wall - 0.3;
			});
			this.scene(context, server, "in_the_rain", 3, 0.0F, 4_000, 9_000, 2, (looks, x, z) -> looks.at(0, 0).thunder > 0.1F ? -1.0 : looks.at(0, 0).rain - 0.6);
			this.scene(context, server, "far_thunderstorm", 25, -4.0F, 11_000, 13_800, 1, (looks, x, z) -> looks.at(0, 0).rain > 0.0F ? -1.0 : looks.at(1_300 * x, 1_300 * z).thunder - 0.5 - looks.at(500 * x, 500 * z).rain);
			this.scene(context, server, "storm_overhead", 30, -5.0F, 6_000, 9_000, 1, (looks, x, z) -> looks.at(0, 0).thunder + looks.at(0, 0).wind() - 1.2);
			this.scene(context, server, "snow_shower", 20, -3.0F, 5_000, 8_000, 3, (looks, x, z) -> looks.at(0, 0).cover > 0.6F ? -1.0 : looks.at(550 * x, 550 * z).rain - 0.45);
			if (System.getenv("ASHES_SCENES") == null) {
				this.mist(context, server);
			}

			if (System.getenv("ASHES_SCENES") != null && System.getenv("ASHES_SCENES").contains("loading")) {
				this.loading(context, server);
			}

			if (System.getenv("ASHES_TIMING") != null) {
				this.time(context, server);
			}

			context.waitTicks(20);
			server.runOnServer(minecraft -> maps(minecraft.overworld()));
		}
	}

	/** Four directions and every day of one season, for some years. */
	private void scene(final ClientGameTestContext context, final TestServerContext server, final String name, final int above, final float pitch, final int from, final int until,
		final int season, final Scene scene) {
		// To look at a few of them only.
		String only = System.getenv("ASHES_SCENES");
		if (only != null && !only.contains(name)) {
			return;
		}

		Found found = server.computeOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			double x = minecraft.getPlayerList().getPlayers().getFirst().getX();
			double z = minecraft.getPlayerList().getPlayers().getFirst().getZ();
			Found best = null;
			double most = 0.0;
			for (int day = 0; day < 60; day++) {
				for (int time = from; time <= until; time += 250) {
					long clock = day / 12 * (long) YEAR + (season * 12L + day % 12) * DAY + time;
					Looks looks = new Looks(at(level, clock), x, z);
					for (int side = 0; side < 8; side++) {
						double angle = side * Math.PI / 4;
						double fits = scene.fits(looks, Math.cos(angle), Math.sin(angle));
						if (fits > most) {
							most = fits;
							best = new Found(clock, x, z, (float) Math.toDegrees(angle) - 90.0F);
						}
					}
				}
			}

			return best;
		});
		if (found == null) {
			Ashes.LOGGER.warn("No sky for {}", name);
			return;
		}

		this.look(context, server, name, found, above, pitch);
	}

	private void look(final ClientGameTestContext context, final TestServerContext server, final String name, final Found found, final int above, final float pitch) {
		server.runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			setTime(level, found.time - 60);
			int ground = level.getChunk((int) found.x >> 4, (int) found.z >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, (int) found.x & 15, (int) found.z & 15);
			minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "tp @a " + found.x + " " + (Math.max(63, ground) + above) + " " + found.z + " " + found.yaw + " " + pitch);
			Sky sky = LocalWeather.sky(level, found.x, found.z);
			Ashes.LOGGER.info("{}: time {} rain {} cover {} thunder {} mist {} wind {}", name, found.time, sky.rain, sky.cover, sky.thunder, sky.mist, sky.wind());
		});
		// The server is busy with new land, so the new time can come late, and so can the maps of the sky.
		context.waitFor(client -> Math.abs(client.level.getOverworldClockTime() - found.time) < 400, 6_000);
		int maps = context.computeOnClient(client -> WeatherClient.mapsOfTheSky());
		context.waitFor(client -> WeatherClient.mapsOfTheSky() >= maps + 3, 6_000);
		context.waitTicks(name.equals("clear") ? 300 : 25);
		context.runOnClient(client -> Ashes.LOGGER.info("{} for the player: time {} cover {} rain {}", name, client.level.getOverworldClockTime(),
			WeatherClient.here().cover, WeatherClient.here().rain));
		boolean flashes = name.contains("thunder") || name.contains("storm");
		for (int shot = 0; shot < (flashes ? 12 : 1); shot++) {
			context.waitTicks(1);
			if (name.equals("far_thunderstorm") && shot % 4 == 0) {
				context.waitFor(client -> !WeatherClient.flashesFarAway(), 1_200);
				context.waitFor(client -> WeatherClient.flashesFarAway(), 1_200);
			}

			context.takeScreenshot(TestScreenshotOptions.of("weather_" + name + (flashes ? "_" + shot : "")).disableCounterPrefix());
		}
	}

	/** Pictures a second and time for a tick, with the weather of the mod and with vanilla's, in turns. Set ASHES_TIMING to the number of rounds. */
	private void time(final ClientGameTestContext context, final TestServerContext server) {
		context.runOnClient(client -> {
			client.options.enableVsync().set(false);
			client.options.framerateLimit().set(260);
			client.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		});
		int rounds = Integer.parseInt(System.getenv("ASHES_TIMING"));
		for (String weather : new String[]{"natural", "thunder"}) {
			double[] frames = new double[2];
			double[] ticks = new double[2];
			// The first two rounds only warm up.
			for (int round = -2; round < rounds * 2; round++) {
				boolean local = Math.floorMod(round, 2) == 0;
				AshesConfig.get().localWeather = local;
				server.runCommand("weather " + (local || !weather.equals("natural") ? weather : "clear"));
				server.runOnServer(minecraft -> setTime(minecraft.overworld(), FRONT));
				context.waitTicks(140);
				for (int look = 0; look < 5; look++) {
					context.waitTicks(20);
					if (round < 0) {
						continue;
					}

					frames[local ? 0 : 1] += context.computeOnClient(Minecraft::getFps) / 5.0 / rounds;
					ticks[local ? 0 : 1] += server.computeOnServer(minecraft -> minecraft.getAverageTickTimeNanos() / 1_000_000.0) / 5.0 / rounds;
				}
			}

			Ashes.LOGGER.info("{}: {} frames a second and {} ms a tick with local weather, {} and {} without", weather, frames[0], ticks[0], frames[1], ticks[1]);
		}

		AshesConfig.get().localWeather = true;
		server.runCommand("weather natural");
		context.waitTicks(120);
	}

	/** The same view while the land is still loading and when it is there, with and without the weather of the mod. */
	private void loading(final ClientGameTestContext context, final TestServerContext server) {
		Found found = server.computeOnServer(minecraft -> {
			var player = minecraft.getPlayerList().getPlayers().getFirst();
			return new Found(24L * DAY + 6_000, player.getX(), player.getZ(), 60.0F);
		});
		String[] names = {"local", "vanilla"};
		for (int i = 0; i < names.length; i++) {
			AshesConfig.get().localWeather = i == 0;
			Found place = new Found(found.time, found.x + 1_600 * (i + 1), found.z + 1_600 * (i + 1), 60.0F);
			this.look(context, server, "loading_" + names[i], place, 60, 22.0F);
			for (int after : new int[]{15, 90}) {
				long until = System.nanoTime() + after * 1_000_000_000L;
				while (System.nanoTime() < until) {
					context.waitTick();
				}

				context.takeScreenshot(TestScreenshotOptions.of("weather_loading_" + names[i] + "_" + after).disableCounterPrefix());
				Ashes.LOGGER.info("loading {} {}: all sections drawn: {}", names[i], after, context.computeOnClient(client -> client.levelRenderer.hasRenderedAllSections()));
			}
		}

		AshesConfig.get().localWeather = true;
	}

	private void mist(final ClientGameTestContext context, final TestServerContext server) {
		Found found = server.computeOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			double x = minecraft.getPlayerList().getPlayers().getFirst().getX();
			double z = minecraft.getPlayerList().getPlayers().getFirst().getZ();
			Found best = null;
			float most = 0.0F;
			for (int day = 24; day < 36; day++) {
				Looks looks = new Looks(at(level, day * (long) DAY + 300), x, z);
				for (int i = -1_500; i <= 1_500; i += 100) {
					for (int j = -1_500; j <= 1_500; j += 100) {
						Sky sky = looks.at(i, j);
						if (sky.mist * (1.0F - sky.cover * 0.5F) > most) {
							most = sky.mist * (1.0F - sky.cover * 0.5F);
							best = new Found(day * (long) DAY + 300, x + i, z + j, 60.0F);
						}
					}
				}
			}

			return best;
		});
		if (found != null) {
			this.look(context, server, "mist_inside", found, 4, 0.0F);
			context.waitTicks(300);
			this.look(context, server, "mist_inside", found, 4, 0.0F);
			this.look(context, server, "mist_from_above", found, 60, 22.0F);
		}
	}

	private static void setTime(final ServerLevel level, final long time) {
		level.getServer().clockManager().setTotalTicks(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD), time);
		level.environmentAttributes().invalidateTickCache();
	}

	private static LocalWeather.View at(final ServerLevel level, final long time) {
		setTime(level, time);
		return LocalWeather.view(level);
	}

	/** The weather from above: 12 × 12 km, every two hours of a summer and an autumn day. Blue is rain, yellow thunder, white clouds. */
	private static void maps(final ServerLevel level) {
		Path folder = FabricLoader.getInstance().getGameDir().resolve("screenshots");
		int size = 300;
		int blocks = 40;
		for (int season = 1; season <= 2; season++) {
			BufferedImage sheet = new BufferedImage(size * 4 + 15, size * 3 + 10, BufferedImage.TYPE_INT_RGB);
			for (int hour = 0; hour < 12; hour++) {
				LocalWeather.View view = at(level, (season * 12L + 5) * DAY + hour * 2_000L);
				Sky sky = new Sky();
				for (int i = 0; i < size; i++) {
					for (int j = 0; j < size; j++) {
						double x = (i - size / 2) * (double) blocks;
						double z = (j - size / 2) * (double) blocks;
						view.at(x, z, sky);
						float height = view.ground(x, z);
						float land = height < 66.0F ? 0.0F : Math.min(1.0F, (height - 60.0F) / 220.0F);
						float red = height < 66.0F ? 40 : 90 + 90 * land;
						float green = height < 66.0F ? 70 : 125 + 45 * land;
						float blue = height < 66.0F ? 110 : 70 + 100 * land;
						red += (225 - red) * sky.cover * 0.6F;
						green += (228 - green) * sky.cover * 0.6F;
						blue += (232 - blue) * sky.cover * 0.6F;
						red += (20 - red) * sky.rain;
						green += (60 - green) * sky.rain;
						blue += (190 - blue) * sky.rain;
						red += (250 - red) * sky.thunder * 0.8F;
						green += (220 - green) * sky.thunder * 0.8F;
						blue += (60 - blue) * sky.thunder * 0.8F;
						sheet.setRGB(hour % 4 * (size + 5) + i, hour / 4 * (size + 5) + j, (int) red << 16 | (int) green << 8 | (int) blue);
					}
				}
			}

			try {
				Files.createDirectories(folder);
				ImageIO.write(sheet, "png", folder.resolve("weather_map_" + (season == 1 ? "summer" : "autumn") + ".png").toFile());
			} catch (IOException e) {
				throw new UncheckedIOException(e);
			}
		}
	}
}
