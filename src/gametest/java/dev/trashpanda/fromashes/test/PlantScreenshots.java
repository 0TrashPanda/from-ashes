package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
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
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/** Looks for each wild plant in a normal world, counts how rare it is, and stands in front of it. */
public class PlantScreenshots implements FabricClientGameTest {
	private static final int CHUNKS = 12;
	/** Some climates are far from the start, so it looks from several places. */
	private static final int PLACES = 4;
	private static final int APART = 1500;
	private static final int AWAY = 5;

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
			// Noon in midsummer.
			server.runCommand("time set 438000");
			this.show(context, world, Plants.WILD_CARROTS, "wild_carrots");
			this.show(context, world, Plants.WILD_POTATOES, "wild_potatoes");
			this.show(context, world, Plants.WILD_BEETROOT, "wild_beetroot");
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
