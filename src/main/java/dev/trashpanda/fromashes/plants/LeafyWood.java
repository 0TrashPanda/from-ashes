package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Inside its crown no wood is bare: leaves grow on top of every log, and around the upper end of every trunk. */
final class LeafyWood extends TreeDecorator {
	static final MapCodec<LeafyWood> CODEC = MapCodec.unit(LeafyWood::new);
	static final TreeDecoratorType<LeafyWood> TYPE = new TreeDecoratorType<>(CODEC);
	/** Counted from the highest log of a trunk. */
	private static final int UPPER_END = 3;
	/** Further down it may show here and there. */
	private static final float COVERED = 0.45F;

	@Override
	protected TreeDecoratorType<?> type() {
		return TYPE;
	}

	@Override
	public void place(final Context context) {
		List<BlockPos> leaves = context.leaves();
		if (leaves.isEmpty()) {
			return;
		}

		int lowest = leaves.stream().mapToInt(BlockPos::getY).min().orElseThrow();
		BlockState leaf = context.level().getBlockState(leaves.getFirst());
		if (!(leaf.getBlock() instanceof LeavesBlock)) {
			return;
		}

		BlockState next = leaf.setValue(LeavesBlock.DISTANCE, 1);
		RandomSource random = context.random();
		Set<BlockPos> wood = new HashSet<>(context.logs());
		for (BlockPos log : context.logs()) {
			if (log.getY() < lowest) {
				continue;
			}

			cover(context, log.above(), next);
			boolean upperEnd = !wood.contains(log.above(UPPER_END));
			for (Direction side : Direction.Plane.HORIZONTAL) {
				if (upperEnd || random.nextFloat() < COVERED) {
					cover(context, log.relative(side), next);
				}
			}
		}
	}

	private static void cover(final Context context, final BlockPos pos, final BlockState leaf) {
		if (context.isAir(pos)) {
			context.setBlock(pos, leaf);
		}
	}
}
