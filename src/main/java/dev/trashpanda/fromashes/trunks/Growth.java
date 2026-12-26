package dev.trashpanda.fromashes.trunks;

import dev.trashpanda.fromashes.youngtrees.YoungTree;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.VineBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

/**
 * Turns the logs of a tree that just grew into one that is as thick as it should be, whatever its shape and however many trunks it has.
 * Used while the world is made, by many threads at once, and it only touches the blocks of the tree and those next to them.
 */
public final class Growth {
	/** As when any tree is placed. */
	private static final int QUIETLY = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_NEIGHBORS;
	private static final int[] AROUND = {0, -1, 1};

	// How thick it is, in sixteenths of a block.
	private static final float LAST_TWIG = 3.0F;
	private static final float SMALLEST_FOOT = 5.5F;
	private static final float THICKEST_FOOT = 14.0F;
	/** For each block of height. */
	private static final float GETS_THICKER = 0.55F;
	/** A willow is short and stout. */
	private static final float STOUT = 1.45F;
	private static final float STOUTEST_FOOT = 16.0F;
	/** Under 1 it stays thick for longer and gets thin near its top. */
	private static final float TAPER = 0.85F;
	private static final float PALM = 8.0F;
	/** From the middle of a great trunk to its bark. */
	private static final float GREAT_TOP = 5.0F;
	private static final float GREAT_FOOT = 9.0F;
	private static final float GREATEST_FOOT = 16.0F;
	private static final float GREAT_GETS_THICKER = 0.4F;

	/** Counted from the highest log of a trunk. There leaves grow on all its sides. */
	private static final int UPPER_END = 3;
	/** Further down the wood may show here and there. */
	private static final float COVERED = 0.45F;

	private static final class Node {
		private final BlockPos pos;
		private @Nullable Node root;
		private Quarter quarter = Quarter.WHOLE;
		private float cost = Float.MAX_VALUE;
		/** To the end of the longest bough that grows on it. */
		private float reach;
		/** The same for the foot of its trunk. */
		private float height;
		private boolean carries;

		private Node(final BlockPos pos) {
			this.pos = pos;
		}

		private boolean isUpright() {
			return this.root == null || this.quarter != Quarter.WHOLE || this.root.pos.equals(this.pos.below()) && this.root.isUpright();
		}
	}

	private Growth() {
	}

	/**
	 * @param trunks what the tree placed as its trunk
	 * @param leaves its crown. What is added to it is added here too
	 */
	public static void of(final WorldGenLevel level, final Set<BlockPos> trunks, final Set<BlockPos> leaves, final RandomSource random) {
		Map<BlockPos, Node> wood = new HashMap<>();
		Block log = null;
		for (BlockPos pos : trunks) {
			BlockState state = level.getBlockState(pos);
			if (state.is(Blocks.CREAKING_HEART)) {
				// It only lives between logs.
				return;
			}

			if (state.is(BlockTags.LOGS) && state.hasProperty(RotatedPillarBlock.AXIS)) {
				wood.put(pos, new Node(pos));
				log = state.getBlock();
			}
		}

		if (log == null || leaves.isEmpty()) {
			return;
		}

		BlockState leaf = level.getBlockState(leaves.iterator().next());
		YoungTree kind = YoungTree.of(leaf, log);
		if (kind == null) {
			return;
		}

		List<Node> grown = connect(level, wood);
		measure(grown);
		if (kind.hasTwigs() && leaf.getBlock() instanceof LeavesBlock) {
			cover(level, wood, grown, leaves, leaf, random);
		}

		for (Node node : grown) {
			level.setBlock(node.pos, state(node, kind), QUIETLY);
			dropVines(level, node.pos);
		}
	}

	/** A round trunk is too thin for vines to lie flat on it. Those on leaves stay. */
	private static void dropVines(final WorldGenLevel level, final BlockPos wood) {
		for (Direction side : Direction.Plane.HORIZONTAL) {
			BlockPos pos = wood.relative(side);
			BlockState vine = level.getBlockState(pos);
			if (vine.is(Blocks.VINE)) {
				BlockState left = vine.setValue(VineBlock.getPropertyForFace(side.getOpposite()), false);
				level.setBlock(pos, VineBlock.PROPERTY_BY_DIRECTION.values().stream().anyMatch(left::getValue) ? left : Blocks.AIR.defaultBlockState(), QUIETLY);
			}
		}
	}

	private static BlockState state(final Node node, final YoungTree kind) {
		float share = node.height <= 0.0F ? 1.0F : (float) Math.pow(node.reach / node.height, TAPER);
		BlockState trunk = Trunks.TRUNK.defaultBlockState().setValue(LivingWood.KIND, kind);
		if (node.quarter != Quarter.WHOLE) {
			float foot = Math.min(GREATEST_FOOT, GREAT_FOOT + GREAT_GETS_THICKER * node.height);
			return trunk.setValue(TrunkBlock.QUARTER, node.quarter).setValue(TrunkBlock.WIDTH, TrunkBlock.width(GREAT_TOP + (foot - GREAT_TOP) * share, node.quarter));
		}

		float foot = Math.clamp(SMALLEST_FOOT + GETS_THICKER * (node.height - 2.0F), SMALLEST_FOOT, THICKEST_FOOT);
		foot = kind == YoungTree.WILLOW ? Math.min(STOUTEST_FOOT, foot * STOUT) : foot;
		float pixels = LAST_TWIG + (foot - LAST_TWIG) * share;
		if (node.isUpright()) {
			return trunk.setValue(TrunkBlock.WIDTH, TrunkBlock.width(kind.hasTwigs() ? pixels : PALM, Quarter.WHOLE));
		}

		return Trunks.BOUGH.defaultBlockState().setValue(LivingWood.KIND, kind).setValue(BoughBlock.FROM, From.between(node.pos, node.root.pos)).setValue(BoughBlock.WIDTH, BoughBlock.width(pixels));
	}

	/** Finds for every log what it grows on, by the shortest way to the ground. Each comes after its root. */
	private static List<Node> connect(final WorldGenLevel level, final Map<BlockPos, Node> wood) {
		PriorityQueue<Node> next = new PriorityQueue<>(Comparator.<Node>comparingDouble(node -> node.cost).thenComparingLong(node -> node.pos.asLong()));
		int lowest = wood.keySet().stream().mapToInt(BlockPos::getY).min().orElseThrow();
		for (Node node : wood.values()) {
			BlockPos below = node.pos.below();
			if (!wood.containsKey(below) && (node.pos.getY() == lowest || level.getBlockState(below).isSolidRender())) {
				node.cost = 0.0F;
				next.add(node);
			}
		}

		great(wood, lowest, next);
		List<Node> grown = new ArrayList<>();
		Set<Node> done = new HashSet<>();
		while (!next.isEmpty()) {
			Node node = next.remove();
			if (!done.add(node)) {
				continue;
			}

			grown.add(node);
			for (int y : AROUND) {
				for (int x : AROUND) {
					for (int z : AROUND) {
						Node beside = wood.get(node.pos.offset(x, y, z));
						int steps = Math.abs(x) + Math.abs(y) + Math.abs(z);
						if (steps == 0 || beside == null || beside.quarter != Quarter.WHOLE || done.contains(beside)) {
							continue;
						}

						// Rather straight up than along, and rather along than over an edge.
						float cost = node.cost + (steps == 1 ? y == 1 ? 1.0F : 1.05F : steps == 2 ? 1.45F : 1.8F);
						if (cost < beside.cost) {
							next.remove(beside);
							beside.cost = cost;
							beside.root = node;
							next.add(beside);
						}
					}
				}
			}
		}

		return grown;
	}

	/** A trunk of two by two, from the ground up. It may lean by a block. */
	private static void great(final Map<BlockPos, Node> wood, final int lowest, final PriorityQueue<Node> next) {
		BlockPos corner = null;
		for (BlockPos pos : wood.keySet()) {
			if (pos.getY() == lowest && isSquare(wood, pos)) {
				corner = pos;
			}
		}

		Node[] under = new Node[4];
		for (float height = 0.0F; corner != null; height++) {
			for (int i = 0; i < 4; i++) {
				Node node = wood.get(corner.offset(i & 1, 0, i >> 1));
				next.remove(node);
				node.quarter = Quarter.at(i & 1, i >> 1);
				node.cost = height;
				node.root = under[i];
				under[i] = node;
				next.add(node);
			}

			BlockPos above = corner.above();
			corner = null;
			for (int x : AROUND) {
				for (int z : AROUND) {
					if (corner == null && isSquare(wood, above.offset(x, 0, z))) {
						corner = above.offset(x, 0, z);
					}
				}
			}
		}
	}

	private static boolean isSquare(final Map<BlockPos, Node> wood, final BlockPos corner) {
		return wood.containsKey(corner) && wood.containsKey(corner.east()) && wood.containsKey(corner.south()) && wood.containsKey(corner.east().south());
	}

	private static void measure(final List<Node> grown) {
		for (Node node : grown.reversed()) {
			if (node.root != null) {
				node.root.carries = true;
				node.root.reach = Math.max(node.root.reach, node.reach + node.cost - node.root.cost);
			}
		}

		for (Node node : grown) {
			node.height = node.root == null ? node.reach : node.root.height;
		}
	}

	/** Inside its crown a tree does not show where its wood ends, and its trunk only here and there. */
	private static void cover(final WorldGenLevel level, final Map<BlockPos, Node> wood, final List<Node> grown, final Set<BlockPos> leaves, final BlockState leaf, final RandomSource random) {
		int lowest = leaves.stream().mapToInt(BlockPos::getY).min().orElseThrow();
		BlockState more = leaf.setValue(LeavesBlock.DISTANCE, 1);
		for (Node node : grown) {
			// The end of a bough has leaves, however low it is.
			if (node.carries && node.pos.getY() < lowest) {
				continue;
			}

			cover(level, node.pos.above(), leaves, more);
			boolean end = !node.carries || !wood.containsKey(node.pos.above(UPPER_END));
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (end || random.nextFloat() < COVERED) {
					cover(level, node.pos.relative(side), leaves, more);
				}
			}
		}
	}

	private static void cover(final WorldGenLevel level, final BlockPos pos, final Set<BlockPos> leaves, final BlockState leaf) {
		BlockState there = level.getBlockState(pos);
		if (there.isAir() || there.is(Blocks.VINE)) {
			leaves.add(pos);
			level.setBlock(pos, leaf, QUIETLY);
		}
	}
}
