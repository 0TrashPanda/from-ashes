package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.Climate;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.function.BooleanSupplier;

/** How snow comes to real land and goes again, half of the way: the first of the winter, thin snow in spring, and deep snow in spring. */
public class ThawScreenshots implements FabricClientGameTest {
	private static final int DAY = SeasonTime.TICKS_PER_DAY;
	private static final int NOON = 6_000;
	private static final int AROUND = 40;
	private static final int FAST = 60;

	private ClientGameTestContext context;
	private TestSingleplayerContext world;
	private BlockPos middle;
	private long clock;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		this.context = context;
		context.getInput().resizeWindow(1280, 720);
		try (var created = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			this.world = created;
			for (String rule : new String[]{"advance_time false", "advance_weather false", "spawn_mobs false", "random_tick_speed 0", "send_command_feedback false"}) {
				this.run("gamerule " + rule);
			}

			this.run("gamemode spectator @a");
			this.run("weather clear");
			// Midsummer, so that the land starts out green.
			this.clock = 18L * DAY + NOON;
			this.run("time set " + this.clock);
			created.getServer().runOnServer(minecraft -> this.middle = this.place(minecraft.overworld()));
			this.run("tp @a " + this.middle.getX() + " " + (this.middle.getY() + 16) + " " + (this.middle.getZ() - 30) + " 0 32");
			context.waitTicks(200);
			created.getConnection().waitForChunksRender();

			this.goOnUntil(() -> this.celsius() < -4.0F);
			this.fall(1, 0.4F);
			this.shot("thaw_first_snow");
			this.fall(1, 0.97F);
			this.shot("thaw_white");
			this.goOnUntil(() -> this.celsius() > 4.0F);
			this.melt(0.6F);
			this.shot("thaw_thin_early");
			this.melt(0.3F);
			this.shot("thaw_thin_late");

			this.goOnUntil(() -> this.celsius() < -4.0F);
			this.run("gamerule max_snow_accumulation_height 6");
			this.fall(6, 0.8F);
			this.shot("thaw_deep_white");
			this.goOnUntil(() -> this.celsius() > 4.0F);
			this.melt(0.6F);
			this.shot("thaw_deep_early");
			this.melt(0.3F);
			this.shot("thaw_deep_late");
		}
	}

	private void run(final String command) {
		this.world.getServer().runCommand(command);
	}

	/** A meadow with some slope, trees and plants. */
	private BlockPos place(final ServerLevel level) {
		BlockPos found = level.findClosestBiome3d(biome -> biome.is(Biomes.PLAINS) || biome.is(Biomes.FLOWER_FOREST) || biome.is(Biomes.MEADOW), new BlockPos(2000, 64, 0), 6400, 32, 64).getFirst();
		return ground(level, found.getX(), found.getZ());
	}

	private static BlockPos ground(final ServerLevel level, final int x, final int z) {
		level.getChunk(x >> 4, z >> 4);
		BlockPos.MutableBlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z)).mutable();
		while (SnowCover.holds(level.getBlockState(pos.below()))) {
			pos.move(0, -1, 0);
		}

		return pos.immutable();
	}

	private float celsius() {
		float[] celsius = new float[1];
		this.world.getServer().runOnServer(minecraft -> celsius[0] = Climate.outsideAllDay(minecraft.overworld(), this.middle, this.clock));
		return celsius[0];
	}

	/** Day by day, because after a longer time away the land is brought up to date all at once. */
	private void goOnUntil(final BooleanSupplier there) {
		this.run("weather clear");
		this.run("gamerule random_tick_speed " + FAST);
		while (!there.getAsBoolean()) {
			this.clock += DAY;
			this.run("time set " + this.clock);
			this.context.waitTicks(20);
		}

		this.run("gamerule random_tick_speed 0");
	}

	private void fall(final int layers, final float share) {
		this.run("weather rain");
		this.untilWhite(() -> this.white(layers) >= share);
	}

	private void melt(final float share) {
		this.run("weather clear");
		this.untilWhite(() -> this.white(1) <= share);
	}

	private void untilWhite(final BooleanSupplier done) {
		this.run("gamerule random_tick_speed " + FAST);
		for (int i = 0; i < 500 && !done.getAsBoolean(); i++) {
			this.context.waitTicks(5);
		}

		this.run("gamerule random_tick_speed 0");
	}

	private float white(final int layers) {
		int[] count = new int[2];
		this.world.getServer().runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			for (int x = -AROUND; x <= AROUND; x += 2) {
				for (int z = -AROUND; z <= AROUND; z += 2) {
					BlockPos pos = ground(level, this.middle.getX() + x, this.middle.getZ() + z);
					var state = level.getBlockState(pos);
					if ((state.isAir() || state.is(BlockTags.SNOW) || SnowCover.holds(state)) && level.canSeeSky(pos)) {
						count[0] += SnowCover.layers(level, pos) >= layers ? 1 : 0;
						count[1]++;
					}
				}
			}
		});
		return count[0] / (float) Math.max(1, count[1]);
	}

	private void shot(final String name) {
		this.run("weather clear");
		this.context.waitTicks(200);
		this.world.getConnection().waitForChunksRender();
		Ashes.LOGGER.info("{}: {} of the ground is white, {} degrees", name, this.white(1), this.celsius());
		this.context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix());
	}
}
