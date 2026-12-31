package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import dev.trashpanda.fromashes.plants.FruitLeavesBlock;
import dev.trashpanda.fromashes.plants.FruitTree;
import dev.trashpanda.fromashes.plants.Plants;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

/** Looks for each wild plant in a normal world, counts how rare it is, and stands in front of it. */
public class PlantScreenshots implements FabricClientGameTest {
	private static final String SPRING = "78000";
	private static final String SUMMER = "438000";
	private static final String LATE_SUMMER = "534000";
	private static final String AUTUMN = "726000";
	private static final String LATE_AUTUMN = "820000";
	private static final String WINTER = "1014000";
	private static final int SOUTH = 5000;
	private static final List<Find> FINDS = List.of(
		new Find(Plants.WILD_CARROTS, "wild_carrots", SUMMER), new Find(Plants.WILD_POTATOES, "wild_potatoes", SUMMER), new Find(Plants.WILD_BEETROOT, "wild_beetroot", SUMMER),
		new Find(Plants.WILD_WHEAT, "wild_wheat", SUMMER), new Find(Plants.NETTLES, "nettles", SPRING), new Find(Plants.WILD_GARLIC, "wild_garlic", SPRING), new Find(Plants.YARROW, "yarrow", SUMMER),
		new Find(Plants.WILD_ROSE, "wild_rose", AUTUMN),
		new Find(Plants.WOAD, "woad", SUMMER), new Find(Plants.WELD, "weld", LATE_SUMMER), new Find(Plants.MADDER, "madder", AUTUMN, SOUTH),
		new Find(Plants.WILD_BARLEY, "wild_barley", SUMMER), new Find(Plants.WILD_MILLET, "wild_millet", SUMMER, SOUTH), new Find(Plants.WILD_PEAS, "wild_peas", SUMMER),
		new Find(Plants.WILD_LENTILS, "wild_lentils", SUMMER, SOUTH), new Find(Plants.WILD_YAM, "wild_yam", SUMMER, SOUTH), new Find(Plants.KALE, "kale", WINTER),
		new Find(Plants.BILBERRY, "bilberry", LATE_SUMMER), new Find(Plants.LINGONBERRY, "lingonberry", AUTUMN), new Find(Plants.HEATHER, "heather", LATE_SUMMER),
		new Find(Plants.ICELAND_MOSS, "iceland_moss", WINTER), new Find(Plants.ALOE, "aloe", SUMMER, SOUTH), new Find(Plants.CATTAIL, "cattail", AUTUMN),
		new Find(Plants.SNOWDROP, "snowdrop", WINTER), new Find(Plants.WINTER_ACONITE, "winter_aconite", WINTER), new Find(Plants.CHRISTMAS_ROSE, "christmas_rose", WINTER),
		new Find(Plants.COMMON_REED, "common_reed", WINTER), new Find(Plants.HOLM_OAK.leaves(), "holm_oak_trees", AUTUMN, SOUTH), new Find(Plants.LAUREL.leaves(), "laurel_trees", AUTUMN, SOUTH),
		new Find(Plants.BANANA_PLANT, "banana_plant", SUMMER, 9000), new Find(Plants.TARO, "taro", SUMMER, 9000), new Find(Plants.RATTAN, "rattan", SUMMER, 9000), new Find(Plants.EBONY.leaves(), "ebony_trees", SUMMER, 9000),
		new Find(Plants.APPLE.leaves(), "apple_trees", AUTUMN), new Find(Plants.HAZEL.leaves(), "hazel_trees", AUTUMN),
		new Find(Plants.PEAR.leaves(), "pear_trees", AUTUMN), new Find(Plants.CHERRY.leaves(), "cherry_trees", SUMMER), new Find(Plants.PLUM.leaves(), "plum_trees", LATE_SUMMER),
		new Find(Plants.WALNUT.leaves(), "walnut_trees", AUTUMN), new Find(Plants.FIG.leaves(), "fig_trees", LATE_SUMMER, SOUTH), new Find(Plants.OLIVE.leaves(), "olive_trees", LATE_AUTUMN, SOUTH),
		new Find(Plants.DATE.leaves(), "date_trees", AUTUMN, SOUTH)
	);
	/** Only these, by name, separated by commas. Everything when it is empty. */
	private static final List<String> WANTED = Arrays.stream(Objects.requireNonNullElse(System.getenv("ASHES_PLANTS"), "").split(",")).filter(name -> !name.isBlank()).toList();
	private static final int ROWS = 4;
	private static final int ABREAST = 5;

	private static final int CHUNKS = 12;
	/** Some climates are far from the start, so it looks from several places. */
	private static final int PLACES = 4;
	private static final int APART = 1500;
	private static final int AWAY = 5;

	/** @param south where to begin looking, in blocks from the start */
	private record Find(Block plant, String name, String time, int south) {
		private Find(final Block plant, final String name, final String time) {
			this(plant, name, time, 0);
		}

		private boolean isTree() {
			return this.plant instanceof LeavesBlock;
		}
	}

	private static Stream<Find> wanted() {
		return FINDS.stream().filter(find -> WANTED.isEmpty() || WANTED.contains(find.name()));
	}

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		// The game tests are loaded here too, and some of them put the whole world in the middle.
		AshesConfig.get().blocksFromHotToCold = new AshesConfig().blocksFromHotToCold;
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("time set " + SUMMER);
			Screenshots.showHud(context, false);
			server.runCommand("gamerule random_tick_speed 0");
			this.stages(context, world);
			this.sideBySide(context, world);
			this.trees(context, world);
			this.hut(context, world);
			server.runCommand("fill -8 218 -4 8 220 10 air");
			server.runCommand("gamerule random_tick_speed 3");
			for (Find find : wanted().toList()) {
				server.runCommand("time set " + find.time());
				this.show(context, world, find);
			}
		}
	}

	/** Every stage of every plant that follows the year, a row for each. */
	private void stages(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		List<Block> plants = wanted().filter(find -> !find.isTree()).map(Find::plant).filter(plant -> plant instanceof YearlyPlant).toList();
		server.runCommand("tp @a 0 220 -4 0 32");
		context.waitTicks(20);
		for (int first = 0; first < plants.size(); first += ROWS) {
			server.runCommand("fill -8 218 -4 8 218 10 grass_block");
			server.runCommand("fill -8 219 -4 8 220 10 air");
			List<Block> rows = plants.subList(first, Math.min(plants.size(), first + ROWS));
			server.runOnServer(minecraft -> {
				for (int row = 0; row < rows.size(); row++) {
					for (Stage stage : Stage.values()) {
						BlockPos pos = new BlockPos(5 - 2 * stage.ordinal(), 219, row * 2);
						minecraft.overworld().setBlock(pos, rows.get(row).defaultBlockState().setValue(YearlyPlant.STAGE, stage), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					}
				}
			});
			server.runCommand("tp @a 0.5 221.5 -4 0 32");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot(TestScreenshotOptions.of("plant_stages_" + first / ROWS).disableCounterPrefix().withSize(1280, 720));
		}
	}

	/** All of them in their season, at eye level, to see whether they can be told apart. */
	private void sideBySide(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		List<BlockState> plants = wanted().filter(find -> !find.isTree()).map(find -> find.plant().defaultBlockState()).map(plant -> plant.hasProperty(YearlyPlant.STAGE) ? plant.setValue(YearlyPlant.STAGE, Stage.RIPE) : plant).toList();
		for (int first = 0; first < plants.size(); first += ABREAST) {
			server.runCommand("fill -8 218 -4 8 218 10 grass_block");
			server.runCommand("fill -8 219 -4 8 220 10 air");
			List<BlockState> row = plants.subList(first, Math.min(plants.size(), first + ABREAST));
			server.runOnServer(minecraft -> {
				for (int i = 0; i < row.size(); i++) {
					BlockPos pos = new BlockPos(ABREAST / 2 - i, 219, 0);
					minecraft.overworld().setBlock(pos, row.get(i), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
				}
			});
			server.runCommand("tp @a 0.5 218.4 -1.9 0 14");
			context.waitTicks(20);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot(TestScreenshotOptions.of("side_by_side_" + first / ABREAST).disableCounterPrefix().withSize(1280, 720));
		}
	}

	/** A roof of reeds. */
	private void hut(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		if (!WANTED.isEmpty() && !WANTED.contains("common_reed")) {
			return;
		}

		server.runCommand("fill -16 218 -8 16 218 10 grass_block");
		server.runCommand("fill -2 219 3 2 220 7 from-ashes:holm_oak_planks hollow");
		server.runCommand("fill -2 221 3 2 221 7 air");
		server.runCommand("fill 0 219 3 0 220 3 air");
		for (int step = 0; step < 3; step++) {
			server.runCommand("fill -3 " + (221 + step) + " " + (2 + step) + " 3 " + (221 + step) + " " + (2 + step) + " from-ashes:thatch_stairs[facing=south]");
			server.runCommand("fill -3 " + (221 + step) + " " + (8 - step) + " 3 " + (221 + step) + " " + (8 - step) + " from-ashes:thatch_stairs[facing=north]");
		}

		server.runCommand("fill -3 224 5 3 224 5 from-ashes:thatch_slab");
		server.runCommand("fill -2 221 4 -2 222 6 from-ashes:thatch keep");
		server.runCommand("fill 2 221 4 2 222 6 from-ashes:thatch keep");
		server.runCommand("tp @a 4.5 219 -3.5 30 -8");
		context.waitTicks(20);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of("thatch").disableCounterPrefix().withSize(1280, 720));
		server.runCommand("fill -4 219 0 4 226 10 air");
	}

	/** A tree of each kind in blossom, with green fruit and with ripe fruit. */
	private void trees(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		List<Stage> stages = List.of(Stage.BLOOM, Stage.GREEN, Stage.RIPE);
		for (FruitTree tree : FruitTree.all()) {
			if (!WANTED.isEmpty() && !WANTED.contains(tree.name() + "_trees")) {
				continue;
			}

			server.runCommand("fill -16 218 -8 16 218 10 grass_block");
			server.runCommand("fill -16 219 -4 16 236 10 air");
			server.runOnServer(minecraft -> {
				ServerLevel level = minecraft.overworld();
				for (int i = 0; i < stages.size(); i++) {
					BlockPos root = new BlockPos(8 - 8 * i, 219, 4);
					for (int tries = 0; tries < 20 && !level.getBlockState(root).is(BlockTags.LOGS); tries++) {
						level.setBlock(root, tree.sapling().defaultBlockState().setValue(BlockStateProperties.AGE_5, 5), Block.UPDATE_CLIENTS);
						tree.sapling().advanceTree(level, root, level.getBlockState(root), level.getRandom());
						if (level.getBlockState(root).is(YoungTrees.TRUNK)) {
							YoungTrees.growUp(level, root, level.getRandom());
						}
					}

					for (BlockPos pos : BlockPos.betweenClosed(root.offset(-5, 0, -5), root.offset(5, 14, 5))) {
						BlockState state = level.getBlockState(pos);
						if (state.is(tree.leaves()) && state.getValue(YearlyPlant.STAGE) == Stage.RESTING && (stages.get(i) == Stage.BLOOM || tree.leaves().bears(state, pos))) {
							level.setBlock(pos, state.setValue(YearlyPlant.STAGE, stages.get(i)), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
						}
					}
				}
			});
			server.runCommand("tp @a 0.5 219 -7.5 0 -8");
			context.waitTicks(30);
			world.getConnection().waitForChunksRender();
			context.takeScreenshot(TestScreenshotOptions.of("tree_" + tree.name()).disableCounterPrefix().withSize(1280, 720));
		}

		server.runCommand("fill -16 218 -8 16 236 10 air");
	}

	/** On the ground a few steps away, where nothing hides the fruit. */
	private void standBefore(final ServerPlayer player, final ServerLevel level, final List<BlockPos> crowns, final String name) {
		for (int away = 8; away >= -8; away--) {
			// In the open if there is one, and otherwise under other trees.
			int light = away > 0 ? 13 : 0;
			int steps = Math.max(4, Math.abs(away));
			for (BlockPos crown : crowns) {
				Block leaves = level.getBlockState(crown).getBlock();
				if (level.getBlockState(crown).getValueOrElse(YearlyPlant.STAGE, null) != Stage.RIPE) {
					continue;
				}

				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos stand = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, crown.relative(side, steps));
					Vec3 eyes = Vec3.atBottomCenterOf(stand).add(0.0, player.getEyeHeight(), 0.0);
					Vec3 target = Vec3.atCenterOf(crown);
					BlockHitResult hit = level.clip(new ClipContext(eyes, target, ClipContext.Block.OUTLINE, ClipContext.Fluid.ANY, player));
					// Not from the bottom of a ravine.
					if (crown.getY() - stand.getY() > 9 || level.getBlockState(stand.below()).is(BlockTags.LEAVES) || level.getBrightness(LightLayer.SKY, stand) < light || !level.getBlockState(hit.getBlockPos()).is(leaves) || hit.getLocation().distanceTo(eyes) < 3.0) {
						continue;
					}

					double drop = eyes.y - target.y;
					player.connection.teleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, side.getOpposite().toYRot(), (float) Math.toDegrees(Math.atan2(drop, steps)));
					return;
				}
			}
		}

		throw new AssertionError("no " + name + " to look at");
	}

	private void show(final ClientGameTestContext context, final TestSingleplayerContext world, final Find find) {
		Block plant = find.plant();
		String name = find.name();
		world.getServer().runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			TagKey<Biome> home = TagKey.create(Registries.BIOME, Ashes.id(name));
			List<BlockPos> found = new ArrayList<>();
			Set<Long> chunks = new HashSet<>();
			int suitable = 0;
			List<String> middles = new ArrayList<>();
			for (int place = 0; place < PLACES; place++) {
				BlockPos from = new BlockPos(place / 2 * APART, 64, find.south() + place % 2 * APART);
				BlockPos middle = Objects.requireNonNull(level.findClosestBiome3d(biome -> biome.is(home), from, 6400, 32, 64), "nowhere for " + name).getFirst();
				middles.add(middle.toShortString() + " " + level.getBiome(middle).unwrapKey().orElseThrow().identifier().getPath());
				for (int x = -CHUNKS * 16; x < CHUNKS * 16; x++) {
					for (int z = -CHUNKS * 16; z < CHUNKS * 16; z++) {
						BlockPos column = middle.offset(x, 0, z);
						level.getChunk(column);
						BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
						pos = find.isTree() ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).below() : pos;
						suitable += level.getBiome(pos).is(home) ? 1 : 0;
						if (level.getBlockState(pos).is(plant)) {
							found.add(pos);
							chunks.add((long) (pos.getX() >> 4) << 32 | pos.getZ() >> 4 & 0xFFFFFFFFL);
						}
					}
				}
			}

			Ashes.LOGGER.info("{}: {} plants in {} chunks, in {} chunks of land or water that suits them, near {}", name, found.size(), chunks.size(), suitable / 256, middles);
			// Some of this ground was there before the clock was set.
			found.forEach(pos -> level.getBlockState(pos).randomTick(level, pos, level.getRandom()));
			if (find.isTree() && plant instanceof YearlyPlant) {
				// A tree does not turn from bare to ripe by itself, because it would have missed its blossom.
				found.forEach(top -> BlockPos.betweenClosed(top.below(12), top).forEach(pos -> {
					BlockState state = level.getBlockState(pos);
					if (state.is(plant)) {
						level.setBlock(pos, ((YearlyPlant) plant).turned(state, level, level.getOverworldClockTime(), pos), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
					}
				}));
				this.standBefore(player, level, found, name);
				return;
			}

			for (int slope = 0; slope <= 3; slope++) {
				for (BlockPos pos : found) {
					for (Direction side : Direction.Plane.HORIZONTAL) {
						BlockPos stand = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos.relative(side, AWAY));
						Vec3 eyes = Vec3.atBottomCenterOf(stand).add(0.0, player.getEyeHeight(), 0.0);
						Vec3 target = Vec3.atCenterOf(pos);
						BlockHitResult hit = level.clip(new ClipContext(eyes, target, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
						if (Math.abs(stand.getY() - pos.getY()) <= slope && level.getFluidState(stand.below()).isEmpty() && hit.getLocation().distanceTo(target) < 0.5) {
							player.connection.teleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, side.getOpposite().toYRot(), (float) Math.toDegrees(Math.atan2(eyes.y - target.y, AWAY)));
							return;
						}
					}
				}
			}

			throw new AssertionError("no " + name + " to look at");
		});
		context.waitTicks(60);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1280, 720));
	}
}
