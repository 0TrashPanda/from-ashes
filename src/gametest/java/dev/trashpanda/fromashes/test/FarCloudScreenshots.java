package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.weather.LocalWeather;
import dev.trashpanda.fromashes.weather.Sky;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.impl.client.gametest.world.TestWorldSaveImpl;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ServerLevelData;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.ToLongFunction;
import java.util.stream.Stream;

/**
 * Clouds before and behind far mountains, as a player sees them from the ground. Two versions show the same clouds, because nothing drifts.
 * {@code ASHES_WORLD} names the folder of a world that has its far land already. It is copied, never changed. {@code ASHES_PLACES} names a
 * file with a place on each line: name=time x z, x and z of the mountain, how high it is, how far to look up or down, seconds to wait. With
 * Iris every picture is taken with the shader pack and without. {@code ASHES_SWITCH} is how often the pack is then switched off and on in
 * each kind of weather, which must not crash.
 */
public class FarCloudScreenshots implements FabricClientGameTest {
	private static final long GAME = 1_000_000L;
	private static final String[] DRIFT = {"driftX", "driftZ", "lastDriftX", "lastDriftZ"};
	private static final boolean IRIS = FabricLoader.getInstance().isModLoaded("iris");

	@Override
	public void runTest(final ClientGameTestContext context) {
		String places = System.getenv("ASHES_PLACES");
		int switches = Integer.parseInt(System.getenv().getOrDefault("ASHES_SWITCH", "0"));
		if (!Screenshots.wanted(this) || places == null && switches == 0) {
			return;
		}

		context.runOnClient(client -> {
			client.options.renderDistance().set(12);
			client.options.fov().set(70);
			client.options.cloudStatus().set(CloudStatus.FANCY);
		});
		context.getInput().resizeWindow(1280, 720);
		AshesConfig.get().localWeather = true;
		try (TestSingleplayerContext world = open(context)) {
			TestServerContext server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule spawn_mobs false");
			server.runCommand("gamemode spectator @a");
			context.waitTicks(100);
			context.getInput().pressKey(InputConstants.KEY_F1);
			if (places != null) {
				for (String line : Files.readAllLines(Path.of(places))) {
					if (!line.isBlank() && !line.startsWith("#")) {
						look(context, server, line.split("[= ]+"));
					}
				}
			}

			if (IRIS && switches > 0) {
				switchPack(context, server, switches);
			}
		} catch (IOException e) {
			throw new UncheckedIOException(e);
		}
	}

	private static TestSingleplayerContext open(final ClientGameTestContext context) throws IOException {
		String kept = System.getenv("ASHES_WORLD");
		if (kept == null) {
			return context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
				settings.setSeed("42");
				settings.setAllowCommands(true);
			}).create();
		}

		Path from = Path.of(kept);
		Path copy = FabricLoader.getInstance().getGameDir().resolve("saves/kept");
		try (Stream<Path> files = Files.walk(from)) {
			for (Path file : (Iterable<Path>) files::iterator) {
				Path to = copy.resolve(from.relativize(file).toString());
				if (Files.isDirectory(file)) {
					Files.createDirectories(to);
				} else if (!file.endsWith("session.lock")) {
					Files.copy(file, to);
				}
			}
		}

		return new TestWorldSaveImpl(context, copy).open();
	}

	private static void look(final ClientGameTestContext context, final TestServerContext server, final String[] place) {
		String name = place[0];
		long time = Long.parseLong(place[1]);
		double x = Double.parseDouble(place[2]);
		double z = Double.parseDouble(place[3]);
		double toX = Double.parseDouble(place[4]) - x;
		double toZ = Double.parseDouble(place[5]) - z;
		server.runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			int ground = level.getChunk((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4).getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x) & 15, (int) Math.floor(z) & 15) + 1;
			double yaw = Math.toDegrees(Math.atan2(toZ, toX)) - 90.0;
			minecraft.getCommands().performPrefixedCommand(minecraft.createCommandSourceStack(), "tp @a " + x + " " + ground + " " + z + " " + yaw + " " + place[7]);
			setTime(level, time - 100);
			LocalWeather.View view = LocalWeather.view(level);
			StringBuilder sky = new StringBuilder();
			for (double share = 0.0; share <= 1.5; share += 0.25) {
				Sky at = new Sky();
				view.at(x + toX * share, z + toZ * share, at);
				sky.append(String.format(" [%.0f: clouds %.0f-%.0f cover %.2f rain %.2f]", Math.hypot(toX, toZ) * share, at.cloudBase(), at.cloudTop(), at.cover, at.rain));
			}

			Ashes.LOGGER.info("{}: eyes at {}, mountain {} high and {} away, on the way{}", name, ground + 1.62, place[6], (int) Math.hypot(toX, toZ), sky);
		});
		pause(context, Integer.parseInt(place[8]));
		shoot(context, server, "far_cloud_" + name, time);
		if (IRIS) {
			shaders(context, false);
			context.waitTicks(100);
			shoot(context, server, "far_cloud_" + name + "_no_pack", time);
			shaders(context, true);
		}
	}

	private static void shoot(final ClientGameTestContext context, final TestServerContext server, final String name, final long time) {
		try {
			context.waitFor(client -> client.levelRenderer.hasRenderedAllSections(), 1_200);
		} catch (AssertionError e) {
			Ashes.LOGGER.warn("{}: the land is not complete", name);
		}

		// First the time of the game, and when the player has it the time of day, which is counted from it.
		server.runOnServer(minecraft -> ((ServerLevelData) minecraft.overworld().getLevelData()).setGameTime(GAME));
		stillUntil(context, level -> level.getGameTime() - GAME - 150);
		server.runOnServer(minecraft -> setTime(minecraft.overworld(), time - 100));
		stillUntil(context, level -> level.getOverworldClockTime() - time);
		context.runOnClient(client -> Ashes.LOGGER.info("{}: taken at time {}", name, client.level.getOverworldClockTime()));
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}

	/** With clouds that have not drifted, until the player has a moment not long after the wanted one. Any other may be from before the clock was set. */
	private static void stillUntil(final ClientGameTestContext context, final ToLongFunction<ClientLevel> since) {
		for (int i = 0; i < 1_000; i++) {
			context.waitTick();
			boolean there = context.computeOnClient(client -> {
				try {
					for (String name : DRIFT) {
						Field drift = Class.forName("dev.trashpanda.fromashes.client.weather.FarSky").getDeclaredField(name);
						drift.setAccessible(true);
						drift.setDouble(null, 0.0);
					}
				} catch (ReflectiveOperationException e) {
					throw new IllegalStateException(e);
				}

				long late = since.applyAsLong(client.level);
				return late >= 0 && late < 20;
			});
			if (there) {
				return;
			}
		}

		throw new AssertionError("The wanted moment never came");
	}

	private static void switchPack(final ClientGameTestContext context, final TestServerContext server, final int times) {
		for (String weather : new String[]{"clear", "rain", "thunder"}) {
			server.runCommand("weather " + weather);
			context.waitTicks(150);
			for (int i = 0; i < 2 * times; i++) {
				shaders(context, i % 2 == 1);
				// Sometimes the next switch comes before the clouds are made anew.
				context.waitTicks(i % 3 == 0 ? 2 : 30);
			}

			context.waitTicks(60);
			context.takeScreenshot(TestScreenshotOptions.of("far_cloud_switched_" + weather).disableCounterPrefix());
			Ashes.LOGGER.info("Switched the shader pack {} times in this weather: {}", 2 * times, weather);
		}
	}

	private static void shaders(final ClientGameTestContext context, final boolean on) {
		context.runOnClient(client -> {
			try {
				Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
				Object config = api.getMethod("getConfig").invoke(api.getMethod("getInstance").invoke(null));
				Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class).invoke(config, on);
			} catch (ReflectiveOperationException e) {
				throw new IllegalStateException(e);
			}
		});
	}

	private static void pause(final ClientGameTestContext context, final int seconds) {
		long until = System.nanoTime() + seconds * 1_000_000_000L;
		while (System.nanoTime() < until) {
			context.waitTick();
		}
	}

	private static void setTime(final ServerLevel level, final long time) {
		level.getServer().clockManager().setTotalTicks(level.registryAccess().getOrThrow(WorldClocks.OVERWORLD), time);
		level.environmentAttributes().invalidateTickCache();
	}
}
