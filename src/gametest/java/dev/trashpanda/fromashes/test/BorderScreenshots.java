package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.geology.RockVariety;
import dev.trashpanda.fromashes.geology.WorldGeology;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.fabricmc.fabric.api.client.gametest.v1.screenshot.TestScreenshotOptions;
import net.fabricmc.fabric.api.client.renderer.v1.Renderer;
import net.minecraft.client.InactivityFpsLimit;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Every kind of border between two grounds: cut open and from close by, and natural cliffs as you find them. */
public class BorderScreenshots implements FabricClientGameTest {
	/** What has to be in the wall, all of it. */
	private static final Map<String, Set<RockVariety>> BORDERS = new LinkedHashMap<>();
	private static final int Y = 68;

	static {
		BORDERS.put("beds", Set.of(RockVariety.LIMESTONE, RockVariety.SANDSTONE));
		BORDERS.put("granite", Set.of(RockVariety.BROKEN_ROCK, RockVariety.GNEISS, RockVariety.SANDSTONE));
		BORDERS.put("basalt", Set.of(RockVariety.BASALT, RockVariety.BAKED_GRANITE, RockVariety.GRANITE));
		BORDERS.put("iron", Set.of(RockVariety.SANDSTONE, RockVariety.RUSTY_SANDSTONE, RockVariety.BANDED_IRONSTONE));
		BORDERS.put("flint", Set.of(RockVariety.LIMESTONE, RockVariety.CHALK, RockVariety.FLINTY_LIMESTONE));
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
			server.runCommand("time set 438000");
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamemode spectator @a");
			server.runCommand("effect give @a night_vision infinite 0 true");
			Screenshots.showHud(context, false);
			context.waitTicks(40);
			List<BlockPos> cliffs = server.computeOnServer(minecraft -> cliffs(minecraft.overworld()));
			for (int i = 0; i < cliffs.size(); i++) {
				BlockPos foot = cliffs.get(i);
				look(context, world, "tp @a " + foot.getX() + ".5 " + (foot.getY() + 3) + " " + (foot.getZ() - 6) + ".5 0 -14", "natural_" + (i + 1));
			}

			String timing = System.getenv("ASHES_TIMING");
			if (timing != null) {
				measure(context, world, cliffs.get(1), Integer.parseInt(timing));
			}

			BORDERS.forEach((name, wanted) -> {
				BlockPos wall = server.computeOnServer(minecraft -> border(minecraft.overworld(), wanted));
				String at = "execute positioned " + wall.getX() + " " + wall.getY() + " " + wall.getZ() + " run ";
				server.runCommand(at + "tp @a ~0.5 ~ ~-7 0 0");
				context.waitTicks(40);
				server.runCommand(at + "fill ~-14 ~-8 ~-14 ~14 ~20 ~ air");
				server.runCommand(at + "fill ~-14 ~21 ~-14 ~14 ~60 ~ air");
				look(context, world, at + "tp @a ~0.5 ~ ~-12 0 0", "border_" + name);
				look(context, world, at + "tp @a ~0.5 ~ ~-3.5 0 0", "border_" + name + "_near");
			});
		}
	}

	/** What the edges cost around a cliff of two rocks: making the faces of its blocks, and the frames after that. On and off take turns. */
	private static void measure(final ClientGameTestContext context, final TestSingleplayerContext world, final BlockPos foot, final int rounds) {
		world.getServer().runCommand("tp @a " + foot.getX() + ".5 " + (foot.getY() + 12) + " " + (foot.getZ() - 30) + ".5 0 8");
		context.runOnClient(client -> {
			client.options.enableVsync().set(false);
			client.options.framerateLimit().set(260);
			client.options.inactivityFpsLimit().set(InactivityFpsLimit.MINIMIZED);
		});
		context.waitTicks(200);
		world.getConnection().waitForChunksRender();
		try {
			for (int round = 0; round < 2 * rounds; round++) {
				boolean on = round % 2 == 0;
				context.runOnClient(client -> {
					AshesConfig.get().blendedEdges = on;
					client.levelExtractor.allChanged();
				});
				context.waitTicks(100);
				int fps = context.computeOnClient(client -> client.getFps());
				context.runOnClient(client -> {
					long start = System.nanoTime();
					int faces = 0;
					for (int again = 0; again < 5; again++) {
						faces = faces(client, foot);
					}

					Ashes.LOGGER.info("Edges {}: {} faces in {} ms, {} frames a second", on ? "on" : "off", faces, (System.nanoTime() - start) / 5_000_000.0, fps);
				});
			}
		} finally {
			AshesConfig.get().blendedEdges = true;
		}
	}

	/** Makes the faces of 4 by 3 by 4 sections, as a chunk that is drawn does. */
	private static int faces(final Minecraft client, final BlockPos foot) {
		var mesh = Renderer.get().mutableMesh();
		var models = client.getModelManager().getBlockStateModelSet();
		var random = RandomSource.create(0L);
		int faces = 0;
		for (BlockPos pos : BlockPos.betweenClosed(foot.offset(-32, -8, -24), foot.offset(31, 39, 39))) {
			BlockState state = client.level.getBlockState(pos);
			if (!state.isSolidRender()) {
				continue;
			}

			BlockPos here = pos.immutable();
			models.get(state).emitQuads(mesh.emitter(), client.level, here, state, random, face -> face != null && client.level.getBlockState(here.relative(face)).isSolidRender());
			faces += mesh.size();
			mesh.clear();
		}

		return faces;
	}

	private static void look(final ClientGameTestContext context, final TestSingleplayerContext world, final String command, final String name) {
		world.getServer().runCommand(command);
		context.waitTicks(100);
		world.getConnection().waitForChunksRender();
		context.takeScreenshot(TestScreenshotOptions.of(name).disableCounterPrefix().withSize(1600, 900));
	}

	private static int height(final ServerLevel level, final int x, final int z) {
		var source = level.getChunkSource();
		return source.getGenerator().getFirstFreeHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, source.randomState());
	}

	/** The foot of the highest cliff in each kind of rock, with a view on it from the north. */
	private static List<BlockPos> cliffs(final ServerLevel level) {
		Geology geology = WorldGeology.of(level);
		List<BlockPos> found = new ArrayList<>();
		for (Rock rock : Rock.values()) {
			BlockPos best = null;
			int highest = 0;
			for (int x = -3000; x <= 3000; x += 60) {
				for (int z = -3000; z <= 3000; z += 60) {
					if (geology.column(x, z).rock(80) != rock) {
						continue;
					}

					int foot = height(level, x, z);
					if (foot < 66) {
						continue;
					}

					int cliff = height(level, x, z + 12) - foot;
					if (cliff > highest && height(level, x, z - 8) <= foot + 1) {
						highest = cliff;
						best = new BlockPos(x, foot, z);
					}
				}
			}

			Ashes.LOGGER.info("A cliff of {} blocks in {} at {}", highest, rock, best);
			if (best != null) {
				found.add(best);
			}
		}

		return found;
	}

	/** The nearest place where a wall of 9 by 9 blocks shows all of these. */
	private static BlockPos border(final ServerLevel level, final Set<RockVariety> wanted) {
		Geology geology = WorldGeology.of(level);
		for (int radius = 0; radius < 9000; radius += 12) {
			for (int side = -radius; side <= radius; side += 12) {
				for (BlockPos pos : new BlockPos[]{new BlockPos(side, Y, radius), new BlockPos(side, Y, -radius), new BlockPos(radius, Y, side), new BlockPos(-radius, Y, side)}) {
					if (shows(geology, pos.south(), wanted) && height(level, pos.getX(), pos.getZ()) > Y + 6) {
						return pos;
					}
				}
			}
		}

		throw new AssertionError("no border with " + wanted);
	}

	private static boolean shows(final Geology geology, final BlockPos middle, final Set<RockVariety> wanted) {
		int[] found = new int[RockVariety.values().length];
		for (int x = -4; x <= 4; x += 2) {
			Geology.Column column = geology.column(middle.getX() + x, middle.getZ());
			for (int y = 5; y >= -3; y -= 2) {
				found[column.variety(middle.getY() + y).ordinal()]++;
			}
		}

		return wanted.stream().allMatch(variety -> found[variety.ordinal()] >= 3);
	}
}
