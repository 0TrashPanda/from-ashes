package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.climate.SnowAndIce;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.trunks.Quarter;
import dev.trashpanda.fromashes.trunks.TrunkBlock;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

/**
 * Trees at eye level: every kind side by side, and the same places in real forests through the year.
 * ASHES_TREES names the scenes and seasons to do, such as "forest,winter,row"; ASHES_PLAIN=true takes them with vanilla's cubes.
 */
public class TreeScreenshots implements FabricClientGameTest {
	static final String[][] SEASONS = {{"spring", "78000"}, {"summer", "438000"}, {"autumn", "726000"}, {"winter", "1014000"}};
	private static final List<String> WANTED = Arrays.stream(Objects.requireNonNullElse(System.getenv("ASHES_TREES"), "").split(",")).filter(name -> !name.isBlank()).toList();
	private static final String[][] ALL_ROWS = {
		{"oak", "fancy_oak", "birch", "dark_oak", "spruce", "pine"},
		{"jungle_tree", "acacia", "cherry", "red_poplar", "swamp_oak", "azalea_tree"},
		{"from-ashes:apple_tree", "from-ashes:pear_tree", "from-ashes:plum_tree", "from-ashes:walnut_tree", "from-ashes:fig_tree", "from-ashes:hazel_tree"},
		{"from-ashes:cherry_tree", "from-ashes:olive_tree", "from-ashes:date_tree", "super_birch_bees", "mega_spruce", "mega_jungle_tree"},
		{"from-ashes:pine_tree", "from-ashes:beech_tree", "from-ashes:ash_tree", "from-ashes:willow_tree", "pale_oak", "mega_pine"},
		{"from-ashes:lime_tree", "from-ashes:maple_tree", "from-ashes:alder_tree", "from-ashes:yew_tree", "from-ashes:holm_oak_tree", "from-ashes:laurel_tree"}
	};
	/** ASHES_ROWS names other ones, such as "oak,oak,oak;birch,birch". */
	private static final String[][] ROWS = System.getenv("ASHES_ROWS") == null ? ALL_ROWS : Arrays.stream(System.getenv("ASHES_ROWS").split(";")).map(row -> row.split(",")).toArray(String[][]::new);
	private static final int APART = 12;
	private static final int YOUNG_AT_ONCE = 14;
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
		List<String> scenes = List.of("row", "young", "outlines", "forest", "birch_forest", "dark_forest", "taiga", "river", "swamp");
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
								server.runCommand("tp @a 0.5 223 -30 0 -7");
								context.waitTicks(10);
							}
						}
					}
				}

				server.runCommand("fill -45 219 -12 45 219 14 air");
				server.runCommand("kill @e[type=text_display]");
			}

			if (wants("young", scenes)) {
				this.young(context, world, seasons);
			}

			if (wants("outlines", scenes)) {
				this.outlines(context, world, seasons);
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

	/** All kinds of young trees, at most three rows at a time, and a hut of poles. */
	private void young(final ClientGameTestContext context, final TestSingleplayerContext world, final List<String> seasons) {
		var server = world.getServer();
		server.runCommand("tp @a 0.5 219 -9 0 0");
		context.waitTicks(20);
		for (int first = 0; first < YoungTree.values().length; first += YOUNG_AT_ONCE) {
			int from = first;
			server.runCommand("fill -45 218 -12 45 218 14 grass_block");
			for (int y = 219; y < 255; y += 10) {
				server.runCommand("fill -45 " + y + " -12 45 " + (y + 9) + " 14 air");
			}

			server.runOnServer(minecraft -> {
				ServerLevel level = minecraft.overworld();
				YoungTree[] kinds = YoungTree.values();
				for (int i = 0; i < YOUNG_AT_ONCE && from + i < kinds.length; i++) {
					YoungTree kind = kinds[from + i];
					BlockPos root = new BlockPos(12 - i % 7 * 4 - i / 7 % 2 * 2, 219, i / 7 * 5);
					if (kind == YoungTree.DATE) {
						level.setBlockAndUpdate(root.below(), Blocks.SAND.defaultBlockState());
					}

					level.setBlock(root, kind.sapling().defaultBlockState(), Block.UPDATE_CLIENTS);
					for (int step = 0; step < 40 && level.getBlockState(root).getBlock() instanceof SaplingBlock sapling; step++) {
						sapling.advanceTree(level, root, level.getBlockState(root), level.getRandom());
					}
				}
			});
			for (String[] season : SEASONS) {
				if (wants(season[0], seasons)) {
					this.season(context, world, season);
					shot(context, "young" + (first == 0 ? "" : first / YOUNG_AT_ONCE + 1) + "_" + season[0]);
				}
			}
		}

		server.runCommand("fill -45 219 -12 45 229 14 air");
		server.runCommand("time set " + SEASONS[1][1]);
		server.runCommand("fill -2 219 0 2 221 4 from-ashes:pole[two=true,east=true] hollow");
		server.runCommand("fill -2 219 1 -2 221 3 from-ashes:pole[two=true,east=false]");
		server.runCommand("fill 2 219 1 2 221 3 from-ashes:pole[two=true,east=false]");
		server.runCommand("fill -2 222 0 2 222 4 from-ashes:pole[axis=z,two=true]");
		server.runCommand("fill 0 219 0 0 220 0 air");
		server.runCommand("fill -7 219 0 -4 220 0 from-ashes:pole");
		server.runCommand("fill -7 221 0 -4 221 0 from-ashes:pole[axis=x]");
		server.runCommand("tp @a -4 220 -5 -20 5");
		context.waitTicks(40);
		shot(context, "poles");
		server.runCommand("fill -45 219 -12 45 229 14 air");
	}

	/** What the game marks when a player looks at the wood, the leaves and the litter of an oak. */
	private void outlines(final ClientGameTestContext context, final TestSingleplayerContext world, final List<String> seasons) {
		var server = world.getServer();
		this.plant(context, world, new String[]{"oak", "birch", "from-ashes:beech_tree", "dark_oak"});
		server.runCommand("setblock 0 219 -6 leaf_litter[segment_amount=1]");
		server.runCommand("setblock 1 219 -6 leaf_litter[segment_amount=3]");
		server.runCommand("gamemode creative @a");
		server.runCommand("attribute @p minecraft:gravity base set 0");
		Map<String, Predicate<BlockState>> looks = new LinkedHashMap<>();
		looks.put("trunk", state -> state.is(Trunks.TRUNK) && state.getValue(TrunkBlock.QUARTER) == Quarter.WHOLE);
		looks.put("great", state -> state.is(Trunks.TRUNK) && state.getValue(TrunkBlock.QUARTER) != Quarter.WHOLE);
		looks.put("near", state -> state.getBlock() instanceof LeavesBlock && state.getValue(LeavesBlock.DISTANCE) == 1);
		looks.put("far", state -> state.getBlock() instanceof LeavesBlock && state.getValue(LeavesBlock.DISTANCE) == 3);
		looks.put("litter", state -> state.is(Blocks.LEAF_LITTER));
		for (String[] season : SEASONS) {
			if (!wants(season[0], seasons)) {
				continue;
			}

			server.runCommand("tp @a 0.5 223 -30 0 -7");
			this.season(context, world, season);
			looks.forEach((name, wanted) -> {
				server.runOnServer(minecraft -> lookAt(minecraft.getPlayerList().getPlayers().getFirst(), wanted));
				context.waitTicks(20);
				shot(context, "outline_" + name + "_" + season[0]);
			});
		}

		server.runCommand("gamemode spectator @a");
		server.runCommand("attribute @p minecraft:gravity base reset");
		server.runCommand("fill -45 219 -12 45 249 14 air");
	}

	private static void lookAt(final ServerPlayer player, final Predicate<BlockState> wanted) {
		ServerLevel level = player.level();
		for (BlockPos pos : BlockPos.betweenClosed(-45, 219, -12, 45, 240, 14)) {
			BlockState state = level.getBlockState(pos);
			if (!wanted.test(state) || !level.getBlockState(pos.north()).isAir() || !level.getBlockState(pos.north(2)).isAir() || !level.getBlockState(pos.north(3)).isAir()) {
				continue;
			}

			Vec3 middle = Vec3.atLowerCornerOf(pos).add(state.getShape(level, pos).toAabbs().getFirst().getCenter());
			Vec3 eye = Vec3.atCenterOf(pos).add(0.4, state.is(Blocks.LEAF_LITTER) ? 1.5 : 0.3, -2.4);
			player.connection.teleport(eye.x, eye.y - player.getEyeHeight(), eye.z, 0.0F, 0.0F);
			player.lookAt(EntityAnchorArgument.Anchor.EYES, middle);
			return;
		}
	}

	private void plant(final ClientGameTestContext context, final TestSingleplayerContext world, final String[] trees) {
		var server = world.getServer();
		server.runCommand("tp @a 0.5 223 -30 0 -7");
		context.waitTicks(20);
		server.runCommand("fill -45 218 -12 45 218 14 grass_block");
		for (int y = 219; y < 255; y += 10) {
			server.runCommand("fill -45 " + y + " -12 45 " + (y + 9) + " 14 air");
		}

		server.runCommand("kill @e[type=text_display]");
		for (int i = 0; i < trees.length; i++) {
			String at = (APART * 5 / 2 - i * APART) + " 219 0";
			String name = trees[i].substring(trees[i].indexOf(':') + 1).replace("_tree", "").replace("_bees", "").replace('_', ' ');
			server.runCommand("summon text_display " + (0.5 + (APART * 5 / 2 - i * APART) * 25.0 / 30.0) + " 219.4 -5 {billboard:\"center\",transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],translation:[0f,0f,0f],scale:[4f,4f,4f]},text:\"" + name + "\"}");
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

		BlockPos middle = Objects.requireNonNull(level.findClosestBiome3d(biome -> biome.is(ResourceKey.create(Registries.BIOME, Identifier.withDefaultNamespace(forest))), near(forest), 6400, 32, 64), "no " + forest).getFirst();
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

		int young = 0;
		for (int x = -48; x < 48; x++) {
			for (int z = -48; z < 48; z++) {
				BlockState foot = level.getBlockState(ground(level, middle.offset(x, 0, z)));
				young += foot.is(YoungTrees.TRUNK) ? 1 : 0;
			}
		}

		Ashes.LOGGER.info("Stand in {}: {} young trees in 36 chunks", forest, young);
		Ashes.LOGGER.info("Stand in {}: {} {} {} {}", forest, place.getX() + 0.5, place.getY(), place.getZ() + 0.5, view.toYRot());
		player.connection.teleport(place.getX() + 0.5, place.getY(), place.getZ() + 0.5, view.toYRot(), -8.0F);
	}

	/** Where to begin to look for it. ASHES_NEAR says another place, such as "-4200 2424". */
	private static BlockPos near(final String forest) {
		String[] near = Objects.requireNonNullElse(System.getenv("ASHES_NEAR"), forest.equals("birch_forest") ? "-2500 2500" : "0 0").split(" ");
		return new BlockPos(Integer.parseInt(near[0]), 64, Integer.parseInt(near[1]));
	}

	/** Found once, so that pictures from before and after a change are from the same spot. */
	private static String known(final String forest) {
		return switch (forest) {
			case "dark_forest" -> "62.5 67 35.5 270.0";
			case "taiga" -> "862.5 127 -746.5 180.0";
			case "forest" -> "294.5 78 -307.5 180.0";
			case "birch_forest" -> "-2482.5 95 2177.5 270.0";
			default -> "";
		};
	}

	private static BlockPos ground(final ServerLevel level, final BlockPos column) {
		level.getChunk(column);
		BlockPos.MutableBlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).mutable();
		while (pos.getY() > level.getMinY() && (level.getBlockState(pos.below()).is(BlockTags.LOGS) || level.getBlockState(pos.below()).is(YoungTrees.TRUNK) || level.getBlockState(pos.below()).is(BlockTags.LEAVES) || level.getBlockState(pos.below()).isAir())) {
			pos.move(Direction.DOWN);
		}

		return pos.immutable();
	}

	static void shot(final ClientGameTestContext context, final String name) {
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}
}
