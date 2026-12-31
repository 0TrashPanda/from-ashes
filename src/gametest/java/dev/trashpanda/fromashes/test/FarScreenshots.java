package dev.trashpanda.fromashes.test;

import com.seibel.distanthorizons.api.DhApi;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * The land that Distant Horizons draws behind the real chunks, through the year. Only runs with that mod:
 * {@code ASHES_SCREENSHOTS=FarScreenshots ./gradlew runClientGameTest -PwithMods=path/to/DistantHorizons.jar}
 */
public class FarScreenshots implements FabricClientGameTest {
	private static final int DAY = 24_000;
	private static final int SEASON = 12 * DAY;
	private static final int NEAR = 6;
	private static final int FAR = 80;

	private record Moment(String name, long clock) {
	}

	private static final Moment WINTER = new Moment("winter", 3L * SEASON + 6L * DAY + 6_000);
	private static final Moment THAW = new Moment("thaw", 4L * SEASON + 2L * DAY + 6_000);
	private static final Moment SUMMER = new Moment("summer", 5L * SEASON + 6L * DAY + 6_000);
	private static final Moment AUTUMN = new Moment("autumn", 6L * SEASON + 6L * DAY + 6_000);
	private static final Moment WINTER_AGAIN = new Moment("winter_again", 7L * SEASON + 6L * DAY + 6_000);
	private static final Moment FIRST_SUMMER = new Moment("summer", SEASON + 6L * DAY + 6_000);

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!FabricLoader.getInstance().isModLoaded("distanthorizons") || !Screenshots.wanted(this)) {
			return;
		}

		String only = System.getenv("ASHES_FAR");
		if (only == null || only.equals("winter")) {
			this.year(context, "from_winter", List.of(WINTER, THAW, SUMMER, AUTUMN, WINTER_AGAIN));
		}

		if (only == null || only.equals("summer")) {
			this.year(context, "from_summer", List.of(FIRST_SUMMER, WINTER));
		}

		if (only == null || only.equals("flowers")) {
			this.year(context, "flowers", List.of(FIRST_SUMMER, new Moment("late_autumn", 32L * DAY + 6_000), new Moment("first_winter", 40L * DAY + 6_000), new Moment("spring", 53L * DAY + 6_000)));
		}
	}

	private void year(final ClientGameTestContext context, final String name, final List<Moment> moments) {
		context.runOnClient(client -> {
			client.options.renderDistance().set(NEAR);
			client.options.simulationDistance().set(NEAR);
			client.options.cloudStatus().set(CloudStatus.OFF);
			// The frames are counted, so nothing may hold them back.
			client.options.enableVsync().set(false);
			client.options.framerateLimit().set(260);
			client.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		});
		// A picture larger than the window shows blue and speckled patches in the land of the other mod, so the window itself is large.
		context.getInput().resizeWindow(1600, 900);
		var config = DhApi.Delayed.configs;
		config.graphics().chunkRenderDistance().setValue(FAR);
		config.graphics().fog().enableDhFog().setValue(false);
		config.graphics().genericRendering().cloudRenderingEnabled().setValue(false);
		config.multiThreading().threadCount().setValue(6);
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("weather clear");
			server.runCommand("time set " + moments.getFirst().clock());
			BlockPos[] found = new BlockPos[1];
			server.runOnServer(minecraft -> found[0] = name.equals("flowers") ? flowers(minecraft.overworld()) : viewpoint(minecraft.overworld()));
			BlockPos view = found[0];
			long start = System.nanoTime();
			// A strip that someone walked through, to the right of the view.
			for (int step = 0; step <= 400; step += 80) {
				server.runCommand("tp @a " + (view.getX() - 160) + " " + (view.getY() + 40) + " " + (view.getZ() + step) + " 0 20");
				context.waitTicks(60);
			}

			this.look(context, world, view);
			this.wait(context, seconds("ASHES_FAR_WAIT", 240));
			Ashes.LOGGER.info("{}: far land after {} s, {} kB on disk", name, (System.nanoTime() - start) / 1_000_000_000L, size(world.getWorldSave().getSaveDirectory()));
			for (Moment moment : moments) {
				server.runCommand("time set " + moment.clock());
				server.runCommand("weather " + (moment.name().startsWith("winter") ? "rain" : "clear"));
				this.look(context, world, view);
				this.wait(context, seconds("ASHES_FAR_SEASON_WAIT", 40));
				server.runCommand("weather clear");
				context.waitTicks(20);
				this.take(context, "far_" + name + "_" + moment.name());
				server.runCommand("tp @a " + view.getX() + " " + (view.getY() + 25) + " " + view.getZ() + " 0 12");
				this.wait(context, 8);
				this.take(context, "far_" + name + "_" + moment.name() + "_low");
			}

			Ashes.LOGGER.info("{}: {} kB on disk at the end", name, size(world.getWorldSave().getSaveDirectory()));
		}
	}

	private void look(final ClientGameTestContext context, final TestSingleplayerContext world, final BlockPos view) {
		world.getServer().runCommand("tp @a " + view.getX() + " " + (view.getY() + 90) + " " + view.getZ() + " 0 25");
		context.waitTicks(40);
	}

	private void take(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
		Ashes.LOGGER.info("{}: {} frames per second", name, context.computeOnClient(client -> client.getFps()));
	}

	/** In seconds of the real clock, because the other mod works at its own pace. */
	private void wait(final ClientGameTestContext context, final int seconds) {
		long until = System.nanoTime() + seconds * 1_000_000_000L;
		while (System.nanoTime() < until) {
			context.waitTick();
		}
	}

	private static int seconds(final String name, final int normal) {
		String value = System.getenv(name);
		return value == null ? normal : Integer.parseInt(value);
	}

	private static long size(final Path save) {
		try (Stream<Path> files = Files.walk(save)) {
			return files.filter(file -> file.getFileName().toString().startsWith("DistantHorizons")).mapToLong(file -> file.toFile().length()).sum() / 1024;
		} catch (IOException e) {
			return -1;
		}
	}

	/** North of a flower forest, so that most of it lies behind the real chunks. */
	private static BlockPos flowers(final ServerLevel level) {
		BlockPos forest = Objects.requireNonNull(level.findClosestBiome3d(biome -> biome.is(Biomes.FLOWER_FOREST), new BlockPos(0, 64, 0), 9000, 32, 64), "no flower forest").getFirst();
		var generator = level.getChunkSource().getGenerator();
		int y = generator.getFirstFreeHeight(forest.getX(), forest.getZ(), Heightmap.Types.WORLD_SURFACE_WG, level, level.getChunkSource().randomState());
		return new BlockPos(forest.getX(), y, forest.getZ() - 130);
	}

	/** South of a high mountain, with low land in front of it. The view is to the south, so it stands to the north. */
	private static BlockPos viewpoint(final ServerLevel level) {
		var generator = level.getChunkSource().getGenerator();
		var random = level.getChunkSource().randomState();
		BlockPos best = BlockPos.ZERO;
		int highest = 0;
		for (int x = -3000; x <= 3000; x += 150) {
			for (int z = -3000; z <= 3000; z += 150) {
				int y = generator.getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
				if (y <= highest) {
					continue;
				}

				int foot = generator.getFirstFreeHeight(x, z - 700, Heightmap.Types.WORLD_SURFACE_WG, level, random);
				if (foot > 66 && foot < 130) {
					highest = y;
					best = new BlockPos(x, foot, z - 700);
				}
			}
		}

		Ashes.LOGGER.info("Summit at {} high, seen from {}", highest, best);
		return best;
	}
}
