package dev.trashpanda.fromashes.test;

import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import dev.trashpanda.fromashes.plants.ForestTree;
import dev.trashpanda.fromashes.plants.FruitTree;
import dev.trashpanda.fromashes.trunks.BoughBlock;
import dev.trashpanda.fromashes.trunks.From;
import dev.trashpanda.fromashes.trunks.LivingWood;
import dev.trashpanda.fromashes.trunks.Trunks;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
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
import java.util.Optional;
import java.util.Queue;
import java.util.Set;

public class TreeTests {
	private static final List<String> SHAPED = List.of("oak", "fancy_oak", "birch", "super_birch_bees", "dark_oak", "pale_oak", "swamp_oak", "jungle_tree", "spruce", "pine", "mega_spruce", "mega_jungle_tree");
	private static final int TIMES = 60;
	private static final int REACH = 11;
	private static final int TALLEST = 45;

	/** Leaves that hang loose fall off a day later, and logs that hang loose look silly. */
	@GameTest(maxTicks = 400)
	public void noLeafHangsLoose(final GameTestHelper helper) {
		List<Identifier> trees = new ArrayList<>(SHAPED.stream().map(Identifier::withDefaultNamespace).toList());
		FruitTree.all().forEach(tree -> trees.add(Ashes.id(tree.name() + "_tree")));
		ForestTree.all().forEach(tree -> trees.add(Ashes.id(tree.name() + "_tree")));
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
					BlockState state = level.getBlockState(log);
					helper.assertTrue(Trunks.is(state), tree + " has a log as thick as a block");
					if (log.getY() >= lowest) {
						openEnd(level, log, state).ifPresent(end -> helper.fail(tree + " has wood with an open end to the " + end));
					}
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

					// A bough knows what it grew on, also over an edge.
					for (BlockPos bough : BlockPos.betweenClosed(pos.offset(-1, -1, -1), pos.offset(1, 1, 1))) {
						BlockState state = level.getBlockState(bough);
						if (state.is(Trunks.BOUGH) && state.getValue(BoughBlock.FROM).of(bough).equals(pos) && loose.remove(bough)) {
							held.add(bough.immutable());
						}
					}
				}

				helper.assertTrue(loose.isEmpty() || SHAPED.contains(tree.getPath()) && !tree.getPath().equals("oak"), tree + " has loose wood: " + loose.stream().map(pos -> pos.subtract(root).toShortString() + " " + level.getBlockState(pos)).toList());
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

	/** Alder and willow keep to the water, and where it is too cold a forest is what it was. */
	@GameTest(maxTicks = 400)
	public void treesStandWhereTheyGrow(final GameTestHelper helper) {
		Set<Block> dry = this.trees(helper, 80, false);
		Set<Block> wet = this.trees(helper, 80, true);
		Set<Block> high = this.trees(helper, 220, false);
		helper.assertTrue(dry.contains(log("beech")) && dry.contains(Blocks.OAK_LOG), "beech and oak do not mix: " + dry);
		helper.assertTrue(!dry.contains(log("alder")) && !dry.contains(log("willow")), "alder or willow without water");
		helper.assertTrue(wet.contains(log("alder")) && wet.contains(log("willow")), "no alder and willow at the water: " + wet);
		helper.assertTrue(!high.contains(log("beech")) && high.contains(Blocks.OAK_LOG), "beech in the cold: " + high);
		helper.succeed();
	}

	/** Where a year is as warm as by the Mediterranean, no birch or common oak stands in a forest. */
	@GameTest(maxTicks = 400)
	public void warmForestsHaveWarmTrees(final GameTestHelper helper) {
		int before = AshesConfig.get().blocksFromHotToCold;
		// So short that the south begins next door.
		AshesConfig.get().blocksFromHotToCold = 1_000;
		try {
			Set<Block> warm = this.trees(helper, 80, false, 180, 8);
			helper.assertTrue(warm.contains(log("holm_oak")) && warm.contains(log("laurel")), "no warm trees: " + warm);
			helper.assertTrue(!warm.contains(Blocks.BIRCH_LOG) && !warm.contains(Blocks.OAK_LOG) && !warm.contains(log("beech")), "northern trees in the south: " + warm);
		} finally {
			AshesConfig.get().blocksFromHotToCold = before;
		}

		helper.assertTrue(!this.trees(helper, 80, false).contains(log("holm_oak")), "a holm oak in the north");
		helper.succeed();
	}

	/** Where the end of the wood can be seen, because no wood and no leaves are in front of it. */
	private static Optional<Direction> openEnd(final ServerLevel level, final BlockPos log, final BlockState wood) {
		if (wood.is(Trunks.TRUNK)) {
			return level.getBlockState(log.above()).isAir() ? Optional.of(Direction.UP) : Optional.empty();
		}

		// A bough is open if nothing grows on it, and it looks out of the leaves on the side away from its root.
		for (BlockPos next : BlockPos.betweenClosed(log.offset(-1, -1, -1), log.offset(1, 1, 1))) {
			BlockState state = level.getBlockState(next);
			if (state.is(Trunks.BOUGH) && state.getValue(BoughBlock.FROM).of(next).equals(log)) {
				return Optional.empty();
			}
		}

		From from = wood.getValue(BoughBlock.FROM);
		return Direction.stream().filter(side -> side.getStepX() * from.x() + side.getStepY() * from.y() + side.getStepZ() * from.z() < 0 && side != Direction.DOWN)
			.filter(side -> level.getBlockState(log.relative(side)).isAir()).findFirst();
	}

	private static Block log(final String wood) {
		return BuiltInRegistries.BLOCK.getValue(Ashes.id(wood + "_log"));
	}

	private Set<Block> trees(final GameTestHelper helper, final int y, final boolean wet) {
		return this.trees(helper, y, wet, -240, 40);
	}

	private Set<Block> trees(final GameTestHelper helper, final int y, final boolean wet, final int north, final int apart) {
		ServerLevel level = helper.getLevel();
		Feature forest = level.registryAccess().lookupOrThrow(Registries.FEATURE).getValueOrThrow(ResourceKey.create(Registries.FEATURE, Identifier.withDefaultNamespace("trees_birch_and_oak_leaf_litter")));
		RandomSource random = RandomSource.create(27);
		Set<Block> logs = new HashSet<>();
		// Far apart, because each kind stands in groups.
		for (int i = 0; i < 150; i++) {
			BlockPos pos = new BlockPos(helper.absolutePos(BlockPos.ZERO).getX() + 40 * (i % 12), y, north + apart * (i / 12));
			for (BlockPos near : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 14, 3))) {
				level.setBlock(near, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			}

			level.setBlock(pos.below(), Blocks.GRASS_BLOCK.defaultBlockState(), Block.UPDATE_CLIENTS);
			level.setBlock(pos.offset(3, -1, 0), (wet ? Blocks.WATER : Blocks.STONE).defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
			forest.place(level, level.getChunkSource().getGenerator(), random, pos);
			BlockState foot = level.getBlockState(pos);
			logs.add(Trunks.is(foot) ? foot.getValue(LivingWood.KIND).log() : foot.getBlock());
		}

		return logs;
	}
}
