package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.growing.Stage;
import dev.trashpanda.fromashes.growing.YearlyPlant;
import dev.trashpanda.fromashes.growing.YearlyPlantBlock;
import dev.trashpanda.fromashes.plants.Plants;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Looks for each wild plant in a normal world, counts how rare it is, and stands in front of it. */
public class PlantScreenshots implements FabricClientGameTest {
	private static final String SPRING = "78000";
	private static final String SUMMER = "438000";
	private static final String LATE_SUMMER = "534000";
	private static final String AUTUMN = "726000";
	private static final String WINTER = "1014000";
	private static final List<Find> FINDS = List.of(
		new Find(Plants.WILD_CARROTS, "wild_carrots", SUMMER), new Find(Plants.WILD_POTATOES, "wild_potatoes", SUMMER), new Find(Plants.WILD_BEETROOT, "wild_beetroot", SUMMER),
		new Find(Plants.NETTLES, "nettles", SPRING), new Find(Plants.WILD_GARLIC, "wild_garlic", SPRING), new Find(Plants.YARROW, "yarrow", SUMMER),
		new Find(Plants.WILD_ROSE, "wild_rose", AUTUMN)
	);
	/** Only these, by name, separated by commas. Everything when it is empty. */
	private static final List<String> WANTED = Arrays.stream(Objects.requireNonNullElse(System.getenv("ASHES_PLANTS"), "").split(",")).filter(name -> !name.isBlank()).toList();
	private static final int ROWS = 4;

	private static final int CHUNKS = 12;
	/** Some climates are far from the start, so it looks from several places. */
	private static final int PLACES = 4;
	private static final int APART = 1500;
	private static final int AWAY = 5;

	private record Find(Block plant, String name, String time) {
	}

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
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule advance_weather false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("time set " + SUMMER);
			Screenshots.showHud(context, false);
			this.stages(context, world);
			for (Find find : FINDS) {
				if (WANTED.isEmpty() || WANTED.contains(find.name())) {
					server.runCommand("time set " + find.time());
					this.show(context, world, find.plant(), find.name());
				}
			}
		}
	}

	/** Every stage of every plant that follows the year, a row for each. */
	private void stages(final ClientGameTestContext context, final TestSingleplayerContext world) {
		var server = world.getServer();
		List<Block> plants = FINDS.stream().map(Find::plant).filter(plant -> plant instanceof YearlyPlantBlock).toList();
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

	private void show(final ClientGameTestContext context, final TestSingleplayerContext world, final Block plant, final String name) {
		world.getServer().runOnServer(minecraft -> {
			ServerPlayer player = minecraft.getPlayerList().getPlayers().getFirst();
			ServerLevel level = player.level();
			TagKey<Biome> home = TagKey.create(Registries.BIOME, Ashes.id(name));
			List<BlockPos> found = new ArrayList<>();
			Set<Long> chunks = new HashSet<>();
			int suitable = 0;
			for (int place = 0; place < PLACES; place++) {
				BlockPos from = new BlockPos(place / 2 * APART, 64, place % 2 * APART);
				BlockPos middle = Objects.requireNonNull(level.findClosestBiome3d(biome -> biome.is(home), from, 6400, 32, 64), "nowhere for " + name).getFirst();
				for (int x = -CHUNKS * 16; x < CHUNKS * 16; x++) {
					for (int z = -CHUNKS * 16; z < CHUNKS * 16; z++) {
						BlockPos column = middle.offset(x, 0, z);
						level.getChunk(column);
						BlockPos pos = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
						suitable += level.getBiome(pos).is(home) ? 1 : 0;
						if (level.getBlockState(pos).is(plant)) {
							found.add(pos);
							chunks.add((long) (pos.getX() >> 4) << 32 | pos.getZ() >> 4 & 0xFFFFFFFFL);
						}
					}
				}
			}

			Ashes.LOGGER.info("{}: {} plants in {} chunks, in {} chunks of land or water that suits them", name, found.size(), chunks.size(), suitable / 256);
			for (BlockPos pos : found) {
				for (Direction side : Direction.Plane.HORIZONTAL) {
					BlockPos stand = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos.relative(side, AWAY));
					BlockPos between = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, pos.relative(side, 2));
					if (stand.getY() == pos.getY() && between.getY() == pos.getY() && level.getFluidState(stand.below()).isEmpty()) {
						player.connection.teleport(stand.getX() + 0.5, stand.getY(), stand.getZ() + 0.5, side.getOpposite().toYRot(), 14.0F);
						return;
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
