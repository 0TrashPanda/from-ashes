package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SnowCover;
import dev.trashpanda.fromashes.core.Ashes;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.levelgen.Heightmap;

/** A meadow in the snow: thin, deep, and in the thaw. And land that was made in winter. */
public class SnowScreenshots implements FabricClientGameTest {
	private static final String WINTER = "time set 1014000";
	private static final int SIZE = 14;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule random_tick_speed 0");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("weather clear");
			server.runCommand("time set 438000");
			server.runCommand("tp @a 0 226 -3 0 30");
			context.waitTicks(40);
			server.runOnServer(minecraft -> meadow(minecraft.overworld()));
			this.shot(context, world, "snow_meadow_summer");
			server.runCommand(WINTER);
			server.runOnServer(minecraft -> snow(minecraft.overworld(), 1, false));
			this.shot(context, world, "snow_meadow_before");
			server.runOnServer(minecraft -> snow(minecraft.overworld(), 1, true));
			this.shot(context, world, "snow_meadow_thin");
			server.runCommand("execute as @a at @s run tp @s 0 222 3 0 35");
			this.shot(context, world, "snow_meadow_thin_near");
			server.runOnServer(minecraft -> snow(minecraft.overworld(), 4, true));
			this.shot(context, world, "snow_meadow_half_near");
			server.runCommand("execute as @a at @s run tp @s 0 226 -3 0 30");
			server.runOnServer(minecraft -> snow(minecraft.overworld(), 7, true));
			this.shot(context, world, "snow_meadow_deep");
			// The thaw does not come everywhere at once.
			server.runOnServer(minecraft -> thaw(minecraft.overworld(), 0.5F));
			server.runCommand("time set 1158000");
			this.shot(context, world, "snow_meadow_thaw");
			server.runOnServer(minecraft -> snow(minecraft.overworld(), 0, true));
			server.runCommand("time set 438000");
			this.shot(context, world, "snow_meadow_summer_again");

			server.runCommand(WINTER);
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				var level = player.level();
				BlockPos plains = level.findClosestBiome3d(biome -> biome.is(net.minecraft.world.level.biome.Biomes.PLAINS) || biome.is(net.minecraft.world.level.biome.Biomes.FLOWER_FOREST)
					|| biome.is(net.minecraft.world.level.biome.Biomes.MEADOW), new BlockPos(2000, 64, 0), 6400, 32, 64).getFirst();
				int y = level.getChunk(plains).getHeight(Heightmap.Types.WORLD_SURFACE, plains.getX() & 15, plains.getZ() & 15);
				player.connection.teleport(plains.getX(), y + 6.0, plains.getZ(), 0.0F, 25.0F);
			});
			context.waitTicks(100);
			this.shot(context, world, "snow_new_land");
			long[] covers = new long[2];
			server.runOnServer(minecraft -> {
				var player = minecraft.getPlayerList().getPlayers().getFirst();
				for (int x = -5; x <= 5; x++) {
					for (int z = -5; z <= 5; z++) {
						var chunk = player.level().getChunk((player.blockPosition().getX() >> 4) + x, (player.blockPosition().getZ() >> 4) + z);
						var layers = chunk.getAttached(SnowCover.COVERS);
						covers[0] += layers == null ? 0 : layers.size();
						covers[1]++;
					}
				}
			});
			Ashes.LOGGER.info("{} covers in {} new chunks", covers[0], covers[1]);
		}
	}

	private void shot(final ClientGameTestContext context, final TestSingleplayerContext world, final String name) {
		context.waitTicks(200);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}

	private static void meadow(final ServerLevel level) {
		var random = net.minecraft.util.RandomSource.createThreadLocalInstance(7);
		String[] things = {"short_grass", "short_grass", "short_grass", "fern", "poppy", "dandelion", "oxeye_daisy", "dead_bush", "oak_sapling", "leaf_litter", "tall_grass",
			"from-ashes:loose_granite", "from-ashes:loose_flint", "from-ashes:stakes", "oak_fence", "sweet_berry_bush[age=1]"};
		var source = level.getServer().createCommandSourceStack().withSuppressedOutput();
		var commands = level.getServer().getCommands();
		commands.performPrefixedCommand(source, "fill -14 216 -4 14 219 24 grass_block");
		for (int x = -SIZE; x <= SIZE; x++) {
			for (int z = 0; z <= 22; z++) {
				if (random.nextFloat() < 0.4F) {
					String thing = things[random.nextInt(things.length)];
					commands.performPrefixedCommand(source, "setblock " + x + " 220 " + z + " " + thing);
					if (thing.equals("tall_grass")) {
						commands.performPrefixedCommand(source, "setblock " + x + " 221 " + z + " tall_grass[half=upper]");
					}
				}
			}
		}

		for (int z = 6; z < 12; z++) {
			commands.performPrefixedCommand(source, "setblock 4 220 " + z + " oak_fence");
		}

		commands.performPrefixedCommand(source, "fill -8 219 8 -4 219 10 farmland[moisture=7]");
		commands.performPrefixedCommand(source, "fill -8 220 8 -4 220 10 wheat[age=3]");
		commands.performPrefixedCommand(source, "setblock 0 220 8 campfire");
	}

	private static void snow(final ServerLevel level, final int layers, final boolean around) {
		for (int x = -SIZE; x <= SIZE; x++) {
			for (int z = -4; z <= 24; z++) {
				BlockPos pos = new BlockPos(x, 220, z);
				var state = level.getBlockState(pos);
				if (SnowCover.holds(state)) {
					SnowCover.lay(level, pos, around ? layers : 0);
				} else if (state.isAir() || state.is(Blocks.SNOW)) {
					level.setBlockAndUpdate(pos, layers == 0 ? Blocks.AIR.defaultBlockState() : Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, layers));
				}
			}
		}
	}

	private static void thaw(final ServerLevel level, final float gone) {
		var random = net.minecraft.util.RandomSource.createThreadLocalInstance(3);
		for (int x = -SIZE; x <= SIZE; x++) {
			for (int z = -4; z <= 24; z++) {
				BlockPos pos = new BlockPos(x, 220, z);
				if (SnowCover.layers(level, pos) > 0) {
					SnowCover.lay(level, pos, random.nextFloat() < gone ? 0 : 1);
				}
			}
		}
	}
}
