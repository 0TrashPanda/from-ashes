package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.regrowth.Regrowth;
import dev.trashpanda.fromashes.regrowth.StumpBlock;
import dev.trashpanda.fromashes.trunks.Trunks;
import dev.trashpanda.fromashes.youngtrees.YoungTree;
import dev.trashpanda.fromashes.youngtrees.YoungTrees;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;

import java.util.Map;
import java.util.TreeMap;

/** A forest and the open land beside it from the air, over a hundred years. ASHES_SCREENSHOTS=RegrowthScreenshots */
public class RegrowthScreenshots implements FabricClientGameTest {
	private static final int YEAR = 48;
	/** In chunks. */
	private static final int REACH = 7;
	private static final int CUT = 40;

	@Override
	public void runTest(final ClientGameTestContext context) {
		if (!Screenshots.wanted(this)) {
			return;
		}

		String at = System.getenv().getOrDefault("ASHES_AT_FOREST", "294 -307");
		int x = Integer.parseInt(at.split(" ")[0]);
		int z = Integer.parseInt(at.split(" ")[1]);
		context.runOnClient(client -> client.options.renderDistance().set(10));
		try (var world = context.worldBuilder().setUseConsistentSettings(false).adjustSettings(settings -> {
			settings.setSeed("42");
			settings.setAllowCommands(true);
		}).create()) {
			var server = world.getServer();
			server.runCommand("gamerule send_command_feedback false");
			server.runCommand("gamerule advance_time false");
			server.runCommand("gamerule random_tick_speed 0");
			server.runCommand("gamemode spectator @a");
			server.runCommand("time set 294000");
			String view = "tp @a " + x + " 165 " + (z + 75) + " 180 52";
			server.runCommand(view);
			context.waitTicks(200);
			this.census(world, x, z, "start", true);
			shot(context, "air_0_start");
			int gone = 0;
			for (int years : new int[]{1, 10, 100}) {
				this.age(world, x, z, years - gone);
				gone = years;
				this.census(world, x, z, "untouched after " + years, false);
			}

			shot(context, "air_1_untouched_100_years");
			server.runOnServer(minecraft -> cut(minecraft.overworld(), x, z));
			this.census(world, x, z, "cut", false);
			shot(context, "air_2_cut");
			gone = 0;
			for (int years : new int[]{1, 10, 100}) {
				this.age(world, x, z, years - gone);
				gone = years;
				this.census(world, x, z, "cut, after " + years, false);
				shot(context, "air_3_cut_after_" + years + "_years");
			}

			server.runCommand("tp @a 1.5 220.5 -5 0 22");
			context.waitTicks(100);
			server.runCommand("fill -12 218 -6 12 218 10 grass_block");
			server.runOnServer(minecraft -> {
				ServerLevel level = minecraft.overworld();
				YoungTree[] kinds = {YoungTree.OAK, YoungTree.BIRCH, YoungTree.WILLOW, YoungTree.HAZEL, YoungTree.SPRUCE};
				for (int i = 0; i < kinds.length; i++) {
					for (int shoots = 0; shoots <= (kinds[i].sproutsFromStump() ? 2 : 0); shoots++) {
						level.setBlockAndUpdate(new BlockPos(4 - 2 * i, 219, 2 * shoots), Regrowth.STUMP.defaultBlockState().setValue(StumpBlock.KIND, kinds[i])
							.setValue(StumpBlock.SIZE, StumpBlock.Size.values()[i % 3]).setValue(StumpBlock.SHOOTS, shoots));
					}
				}

				for (int i = 0; i < 4; i++) {
					level.setBlockAndUpdate(new BlockPos(7 + i % 2, 219, 1 + i / 2), Regrowth.STUMP.defaultBlockState().setValue(StumpBlock.KIND, YoungTree.DARK_OAK).setValue(StumpBlock.SIZE, StumpBlock.Size.values()[3 + i]));
				}
			});
			shot(context, "stumps");
		}
	}

	private static void shot(final ClientGameTestContext context, final String name) {
		// Not until all chunks are drawn: on a busy computer that takes longer than the test waits.
		context.waitTicks(300);
		TreeScreenshots.shot(context, name);
	}

	private void age(final TestSingleplayerContext world, final int x, final int z, final int years) {
		world.getServer().runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			for (int cx = -REACH; cx <= REACH; cx++) {
				for (int cz = -REACH; cz <= REACH; cz++) {
					Regrowth.age(level, level.getChunk((x >> 4) + cx, (z >> 4) + cz), years * YEAR);
				}
			}
		});
	}

	/** Counts the trees by the biome of the chunk. */
	private void census(final TestSingleplayerContext world, final int x, final int z, final String when, final boolean first) {
		world.getServer().runOnServer(minecraft -> {
			ServerLevel level = minecraft.overworld();
			Map<String, Integer> trees = new TreeMap<>();
			int all = 0;
			for (int cx = -REACH; cx <= REACH; cx++) {
				for (int cz = -REACH; cz <= REACH; cz++) {
					LevelChunk chunk = level.getChunk((x >> 4) + cx, (z >> 4) + cz);
					if (first) {
						Regrowth.survey(level, chunk);
					}

					int count = Regrowth.count(level, chunk);
					all += count;
					trees.merge(level.getBiome(chunk.getPos().getBlockAt(8, 80, 8)).unwrapKey().orElseThrow().identifier().getPath(), count, Integer::sum);
				}
			}

			Ashes.LOGGER.info("timing census {}: {} trees {}", when, all, trees);
		});
	}

	/** Most of the wood in the middle, as people would. One tree in six stays. */
	private static void cut(final ServerLevel level, final int x, final int z) {
		for (BlockPos pos : BlockPos.betweenClosed(x - CUT, 62, z - CUT, x + CUT, 130, z + CUT)) {
			BlockState state = level.getBlockState(pos);
			boolean spared = (Math.floorDiv(pos.getX(), 11) * 7 + Math.floorDiv(pos.getZ(), 11) * 13) % 6 == 0;
			if (!spared && (Trunks.is(state) || state.is(YoungTrees.TRUNK) || state.getBlock() instanceof LeavesBlock || state.is(Blocks.VINE) || state.is(Blocks.BEE_NEST))) {
				level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
			}
		}
	}
}
