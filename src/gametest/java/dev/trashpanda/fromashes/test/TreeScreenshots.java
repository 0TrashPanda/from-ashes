package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Trees at eye level: every kind side by side, and the same places in real forests through the year.
 * ASHES_TREES names the scenes and seasons to do, such as "forest,winter,row"; ASHES_PLAIN=true takes them with vanilla's cubes.
 */
public class TreeScreenshots implements FabricClientGameTest {
	static final String[][] SEASONS = {{"spring", "78000"}, {"summer", "438000"}, {"autumn", "726000"}, {"winter", "1014000"}};
	private static final List<String> WANTED = Arrays.stream(Objects.requireNonNullElse(System.getenv("ASHES_TREES"), "").split(",")).filter(name -> !name.isBlank()).toList();
	private static final String[][] ROWS = {
		{"oak", "fancy_oak", "birch", "dark_oak", "spruce", "pine"},
		{"jungle_tree", "acacia", "cherry", "red_poplar", "swamp_oak", "azalea_tree"},
		{"from-ashes:apple_tree", "from-ashes:pear_tree", "from-ashes:plum_tree", "from-ashes:walnut_tree", "from-ashes:fig_tree", "from-ashes:hazel_tree"},
		{"from-ashes:cherry_tree", "from-ashes:olive_tree", "from-ashes:date_tree", "super_birch_bees", "mega_spruce", "mega_jungle_tree"},
		{"from-ashes:pine_tree", "from-ashes:beech_tree", "from-ashes:ash_tree", "from-ashes:willow_tree"},
		{"from-ashes:lime_tree", "from-ashes:maple_tree", "from-ashes:alder_tree", "from-ashes:yew_tree"}
	};
	private static final int APART = 10;
	static final String[] FORESTS = {"forest", "birch_forest", "dark_forest", "taiga", "river", "swamp"};

	private static boolean wants(final String name, final List<String> all) {
		return WANTED.stream().noneMatch(all::contains) || WANTED.contains(name);
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		AshesConfig.get().blocksFromHotToCold = new AshesConfig().blocksFromHotToCold;
		AshesConfig.get().bushyLeaves = !"true".equals(System.getenv("ASHES_PLAIN"));
		List<String> seasons = Arrays.stream(SEASONS).map(season -> season[0]).toList();
		List<String> scenes = List.of("row", "forest", "birch_forest", "dark_forest", "taiga", "river", "swamp");
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamerule random_tick_speed 0");
			server.runCommand("gamemode spectator @a");
			server.runCommand("time set " + SEASONS[1][1]);
			if (wants("row", scenes)) {
				for (int row = 0; row < ROWS.length; row++) {
					this.plant(context, world, ROWS[row]);
					for (String[] season : SEASONS) {
						if (wants(season[0], seasons)) {
							this.season(context, world, season);
							shot(context, "row" + row + "_" + season[0]);
							if (season[0].equals("summer")) {
								server.runCommand("tp @a 7 220 -10 -10 -12");
								context.waitTicks(10);
								shot(context, "close" + row + "_" + season[0]);
								server.runCommand("tp @a 0.5 222 -26 0 -7");
								context.waitTicks(10);
							}
						}
					}
				}

				server.runCommand("fill -45 219 -12 45 219 14 air");
			}

			for (String forest : FORESTS) {
				if (!wants(forest, scenes)) {
					continue;
				}

				server.runCommand("time set " + SEASONS[1][1]);
				server.runOnServer(minecraft -> stand(minecraft.getPlayerList().getPlayers().getFirst(), forest));
				context.waitTicks(100);
				for (String[] season : SEASONS) {
					if (wants(season[0], seasons)) {
						this.season(context, world, season);
						shot(context, forest + "_" + season[0]);
						server.runCommand("execute as @a at @s run tp @s ^ ^14 ^-22 ~ 22");
						context.waitTicks(40);
						world.getConnection().waitForChunksRender();
						shot(context, forest + "_far_" + season[0]);
						server.runCommand("execute as @a at @s rotated ~ 0 run tp @s ~ ~ ~ ~ 0");
						server.runOnServer(minecraft -> stand(minecraft.getPlayerList().getPlayers().getFirst(), forest));
						context.waitTicks(10);
					}
				}
			}
		}
	}

	private void season(final ClientGameTestContext context, final TestSingleplayerContext world, final String[] season) {
		var server = world.getServer();
		server.runCommand("time set " + season[1]);
		server.runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			for (int x = -7; x <= 7; x++) {
				for (int z = -7; z <= 7; z++) {
					SnowAndIce.settle(player.level(), player.level().getChunk((player.blockPosition().getX() >> 4) + x, (player.blockPosition().getZ() >> 4) + z));
				}
			}
		});
		// The world is drawn again a few chunks per tick.
		context.waitTicks(200);
		world.getConnection().waitForChunksRender();
	}

	private void plant(final ClientGameTestContext context, final TestSingleplayerContext world, final String[] trees) {
		var server = world.getServer();
		server.runCommand("tp @a 0.5 222 -26 0 -7");
		context.waitTicks(20);
		server.runCommand("fill -45 218 -12 45 218 14 grass_block");
		for (int y = 219; y < 255; y += 10) {
			server.runCommand("fill -45 " + y + " -12 45 " + (y + 9) + " 14 air");
		}

		for (int i = 0; i < trees.length; i++) {
			String at = (APART * 5 / 2 - i * APART) + " 219 0";
			for (int tries = 0; tries < 12; tries++) {
				server.runCommand("execute if block " + at + " air run place feature " + trees[i] + " " + at);
			}
		}

		context.waitTicks(20);
	}

	/** In the open at the edge of the trees, looking at as many of them as possible. The ground decides, so that it is the same place whatever the trees look like. */
	static void stand(final ServerPlayer player, final String forest) {
		ServerLevel level = player.level();
		String[] at = Objects.requireNonNullElse(System.getenv("ASHES_AT_" + forest.toUpperCase()), known(forest)).split(" ");
		if (at.length == 4) {
			player.connection.teleport(Double.parseDouble(at[0]), Double.parseDouble(at[1]), Double.parseDouble(at[2]), Float.parseFloat(at[3]), -8.0F);
			return;
		}

		BlockPos middle = Objects.requireNonNull(level.findClosestBiome3d(biome -> biome.is(ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(forest))), new BlockPos(-2500, 64, 2500), 6400, 32, 64), "no " + forest).getFirst();
		int best = 0;
		BlockPos place = middle;
		Direction view = Direction.NORTH;
		for (int x = -64; x <= 64; x += 3) {
			for (int z = -64; z <= 64; z += 3) {
				BlockPos ground = ground(level, middle.offset(x, 0, z));
				if (level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, ground).getY() != ground.getY() || !level.getFluidState(ground.below()).isEmpty()) {
					continue;
				}

				for (Direction side : Direction.Plane.HORIZONTAL) {
					int trees = 0;
					for (int along = 1; along <= 30; along++) {
						for (int across = -along / 2; across <= along / 2; across += 2) {
							BlockPos column = ground.relative(side, along).relative(side.getClockWise(), across);
							boolean crown = level.getBlockState(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).below()).is(BlockTags.LEAVES);
							int rise = Math.abs(ground(level, column).getY() - ground.getY());
							trees += rise > (along < 12 ? 1 : 4) ? -3 : crown ? along < 8 ? -8 : 1 : 0;
						}
					}

					if (trees > best) {
						best = trees;
						place = ground;
						view = side;
					}
				}
			}
		}

		Ashes.LOGGER.info("Stand in {}: {} {} {} {}", forest, place.getX() + 0.5, place.getY(), place.getZ() + 0.5, view.toYRot());
		player.connection.teleport(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, view.toYRot(), -8.0F);
	}

	/** Found once, so that pictures from before and after a change are from the same spot. */
	private static String known(final String forest) {
		return switch (forest) {
			case "forest" -> "294.5 78 -307.5 180.0";
			case "dark_forest" -> "62.5 67 35.5 270.0";
			case "taiga" -> "862.5 127 -746.5 180.0";
			default -> "";
		};
	}

	private static BlockPos ground(final ServerLevel level, final BlockPos column) {
		level.getChunk(column);
		BlockPos.MutableBlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).mutable();
		while (pos.getY() > level.getMinY() && (level.getBlockState(pos.below()).is(BlockTags.LOGS) || level.getBlockState(pos.below()).is(BlockTags.LEAVES) || level.getBlockState(pos.below()).isAir())) {
			pos.move(Direction.DOWN);
		}

		return pos.immutable();
	}

	static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}
}
