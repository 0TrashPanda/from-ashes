package dev.trashpanda.fromashes.test;

import com.mojang.blaze3d.platform.InputConstants;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Landforms;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.geology.WorldGeology;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The same places with and without the rock showing in the land, and what it costs to generate them. */
public class LandformScreenshots implements FabricClientGameTest {
	private static final int TIMED = 9;
	private static final List<String> TREES = List.of("forest", "taiga", "jungle", "grove", "swamp");

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		List<BlockPos> places = new ArrayList<>();
		// The first two rounds take the pictures and warm the game up. To compare the time, set ASHES_TIMING to a number of extra rounds:
		// on and off take turns, so neither has the advantage.
		String timing = System.getenv("ASHES_TIMING");
		int rounds = 2 + (timing == null ? 0 : Integer.parseInt(timing));
		try {
			for (int round = 0; round < rounds; round++) {
				this.look(context, round % 2 == 0, round, places);
			}
		} finally {
			AshesConfig.get().rockShapesLand = true;
		}
	}

	private void look(final ClientGameTestContext context, final boolean shaped, final int round, final List<BlockPos> places) {
		AshesConfig.get().rockShapesLand = shaped;
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("time set noon");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			context.waitTicks(100);
			server.runOnServer(minecraft -> this.time(minecraft.overworld(), shaped, round));
			if (round > 1) {
				return;
			}

			if (round == 0) {
				server.runOnServer(minecraft -> {
					for (Rock rock : Rock.values()) {
						places.add(find(minecraft.overworld(), rock));
						this.checkGround(minecraft.overworld(), places.getLast());
					}
				});
				context.getInput().pressKey(InputConstants.KEY_F1);
			}

			context.runOnClient(client -> client.options.renderDistance().set(12));
			for (Rock rock : Rock.values()) {
				BlockPos place = places.get(rock.ordinal());
				server.runCommand("tp @a " + place.getX() + " " + (place.getY() + 50) + " " + (place.getZ() - 95) + " 0 24");
				// Waiting for the chunks to render never ends once the view distance was changed.
				context.waitTicks(500);
				context.takeScreenshot(TestScreenshotOptions.of("land_" + rock.name().toLowerCase(Locale.ROOT) + (shaped ? "" : "_off")).disableCounterPrefix().withSize(1280, 720));
			}
		}
	}

	private void time(final ServerLevel level, final boolean shaped, final int round) {
		int chunks = 0;
		long start = System.nanoTime();
		for (int[] center : new int[][]{{400, 400}, {-400, 300}, {300, -500}}) {
			for (int x = -TIMED; x <= TIMED; x++) {
				for (int z = -TIMED; z <= TIMED; z++) {
					level.getChunk(center[0] + x, center[1] + z);
					chunks++;
				}
			}
		}

		Ashes.LOGGER.info("Round {}, landforms {}: {} chunks in {} ms", round, shaped ? "on" : "off", chunks, (System.nanoTime() - start) / 1_000_000L);
	}

	/** Rock in the terrain has to be the rock that loose rocks and the shape of the land ask for. */
	private void checkGround(final ServerLevel level, final BlockPos center) {
		Geology geology = WorldGeology.of(level);
		int checked = 0;
		int bare = 0;
		int lava = 0;
		for (int chunkX = (center.getX() >> 4) - 4; chunkX <= (center.getX() >> 4) + 4; chunkX++) {
			for (int chunkZ = (center.getZ() >> 4) - 4; chunkZ <= (center.getZ() >> 4) + 4; chunkZ++) {
				LevelChunk chunk = level.getChunk(chunkX, chunkZ);
				for (int i = 0; i < 16; i += 5) {
					int x = chunkX * 16 + i;
					int z = chunkZ * 16 + 15 - i;
					Geology.Column column = geology.column(x, z);
					int top = chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15);
					for (int y = top; y > 0; y--) {
						RockVariety found = GeologyBlocks.variety(chunk.getBlockState(new BlockPos(x, y, z)));
						if (found == null) {
							continue;
						}

						checked++;
						bare += y == top ? 1 : 0;
						RockVariety expected = column.variety(y);
						if (found != expected && !(found.isCrumbly() && found.rock() == expected.rock())) {
							if (found != RockVariety.BASALT || !isCooledLava(level, new BlockPos(x, y, z))) {
								throw new AssertionError(found + " instead of " + expected + " at " + x + " " + y + " " + z);
							}

							lava++;
						}
					}
				}
			}
		}

		Ashes.LOGGER.info("{} blocks of rock are where they should be, {} of them bare, {} are cooled lava", checked, bare, lava);
		if (checked < 1000) {
			throw new AssertionError("no rock found");
		}
	}

	/** Lava that met water turns into basalt, whatever the rock around it. */
	private static boolean isCooledLava(final ServerLevel level, final BlockPos pos) {
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-4, -4, -4), pos.offset(4, 4, 4))) {
			if (level.getFluidState(near).is(FluidTags.LAVA)) {
				return true;
			}
		}

		return false;
	}

	/** The hilliest place around spawn with mostly this rock at the surface. */
	private static BlockPos find(final ServerLevel level, final Rock rock) {
		Geology geology = WorldGeology.of(level);
		var generator = level.getChunkSource().getGenerator();
		var random = level.getChunkSource().randomState();
		BlockPos best = null;
		float bestScore = -1.0F;
		Landforms landforms = new Landforms(geology);
		for (int x = -6080; x <= 6080; x += 320) {
			for (int z = -6080; z <= 6080; z += 320) {
				if (level.getUncachedBiome(x, 96, z).is(biome -> TREES.stream().anyMatch(tree -> biome.identifier().getPath().contains(tree)))) {
					continue;
				}

				float score = 0.0F;
				int lowest = Integer.MAX_VALUE;
				int highest = 0;
				for (int side = -48; side <= 48; side += 32) {
					for (int along = -48; along <= 48; along += 32) {
						int y = generator.getFirstFreeHeight(x + side, z + along, Heightmap.Types.OCEAN_FLOOR_WG, level, random);
						lowest = Math.min(lowest, y);
						highest = Math.max(highest, y);
						score += geology.column(x + side, z + along).rock(y - 1) == rock ? 4.0F : 0.0F;
						score += rock == Rock.GRANITE ? 0.0F : Math.abs(landforms.shape(x + side, z + along, y) - y);
					}
				}

				if (lowest < 66 || highest > 140) {
					continue;
				}

				score += Math.min(highest - lowest, 45);
				if (score > bestScore) {
					bestScore = score;
					best = new BlockPos(x, (lowest + highest) / 2, z);
				}
			}
		}

		Ashes.LOGGER.info("{} at {}", rock, best);
		return best;
	}
}
