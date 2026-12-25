package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.plants.FruitTree;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

public class TreeTests {
	private static final List<String> SHAPED = List.of("oak", "fancy_oak", "birch", "super_birch_bees", "dark_oak", "pale_oak", "swamp_oak", "jungle_tree", "spruce", "pine", "mega_spruce", "mega_jungle_tree");
	private static final int TIMES = 25;
	private static final int REACH = 11;
	private static final int TALLEST = 45;

	/** Leaves that hang loose fall off a day later, and logs that hang loose look silly. */
	@GameTest(maxTicks = 400)
	public void noLeafHangsLoose(final GameTestHelper helper) {
		List<Identifier> trees = new ArrayList<>(SHAPED.stream().map(Identifier::withDefaultNamespace).toList());
		FruitTree.all().forEach(tree -> trees.add(Ashes.id(tree.name() + "_tree")));
		ServerLevel level = helper.getLevel();
		// High above the other tests.
		BlockPos root = helper.absolutePos(BlockPos.ZERO).atY(200);
		RandomSource random = RandomSource.create(26);
		for (Identifier tree : trees) {
			Feature feature = level.registryAccess().lookupOrThrow(Registries.FEATURE).getValueOrThrow(ResourceKey.create(Registries.FEATURE, tree));
			int grown = 0;
			int logs = 0;
			int leaves = 0;
			for (int i = 0; i < TIMES; i++) {
				for (BlockPos ground : BlockPos.betweenClosed(root.offset(-1, -1, -1), root.offset(2, -1, 2))) {
					level.setBlock(ground, (tree.getPath().startsWith("date") ? Blocks.SAND : Blocks.GRASS_BLOCK).defaultBlockState(), Block.UPDATE_CLIENTS);
				}

				grown += feature.place(level, level.getChunkSource().getGenerator(), random, root) ? 1 : 0;
				Set<BlockPos> wood = new HashSet<>();
				Set<BlockPos> crown = new HashSet<>();
				for (BlockPos pos : BlockPos.betweenClosed(root.offset(-REACH, 0, -REACH), root.offset(REACH, TALLEST, REACH))) {
					BlockState state = level.getBlockState(pos);
					if (state.is(BlockTags.LOGS)) {
						wood.add(pos.immutable());
					} else if (state.getBlock() instanceof LeavesBlock) {
						crown.add(pos.immutable());
						helper.assertTrue(state.getValue(LeavesBlock.DISTANCE) < LeavesBlock.DECAY_DISTANCE, tree + " has a leaf that will decay");
					}
				}

				int lowest = crown.stream().mapToInt(BlockPos::getY).min().orElseThrow();
				for (BlockPos log : wood) {
					helper.assertTrue(log.getY() < lowest || !level.getBlockState(log.above()).isAir() || tree.getPath().startsWith("hazel"), tree + " has a bare top");
				}

				logs += wood.size();
				leaves += crown.size();
				Set<BlockPos> loose = new HashSet<>(wood);
				Queue<BlockPos> held = new ArrayDeque<>(List.of(root));
				loose.remove(root);
				while (!held.isEmpty()) {
					BlockPos pos = held.remove();
					for (Direction side : Direction.values()) {
						if (loose.remove(pos.relative(side))) {
							held.add(pos.relative(side));
						}
					}
				}

				helper.assertTrue(loose.isEmpty() || SHAPED.contains(tree.getPath()) && !tree.getPath().equals("oak"), tree + " has loose wood");
				for (BlockPos pos : BlockPos.betweenClosed(root.offset(-REACH, -1, -REACH), root.offset(REACH, TALLEST, REACH))) {
					if (!level.getBlockState(pos).isAir()) {
						level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
					}
				}
			}

			helper.assertTrue(grown == TIMES, tree + " grew " + grown + " times");
			Ashes.LOGGER.info("{}: {} logs and {} leaves on average", tree, logs / (float) TIMES, leaves / (float) TIMES);
		}

		helper.succeed();
	}
}
