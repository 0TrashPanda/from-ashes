package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

/** Thin twigs with leaves that hang from the edge of a crown, as on a birch. */
final class HangingTwigs extends TreeDecorator {
	static final MapCodec<HangingTwigs> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(twigs -> twigs.chance),
		Codec.intRange(1, LeavesBlock.DECAY_DISTANCE).fieldOf("longest").forGetter(twigs -> twigs.longest)
	).apply(instance, HangingTwigs::new));
	static final TreeDecoratorType<HangingTwigs> TYPE = new TreeDecoratorType<>(CODEC);
	/** Between the lowest leaves and the ground. */
	private static final int LOWEST = 1;

	private final float chance;
	private final int longest;

	private HangingTwigs(final float chance, final int longest) {
		this.chance = chance;
		this.longest = longest;
	}

	@Override
	protected TreeDecoratorType<?> type() {
		return TYPE;
	}

	@Override
	public void place(final Context context) {
		if (context.logs().isEmpty()) {
			return;
		}

		RandomSource random = context.random();
		int ground = context.logs().stream().mapToInt(BlockPos::getY).min().orElseThrow();
		Map<BlockPos, Integer> distances = distances(context);
		for (BlockPos leaf : List.copyOf(context.leaves())) {
			int distance = distances.getOrDefault(leaf, LeavesBlock.DECAY_DISTANCE);
			BlockState leaves = context.level().getBlockState(leaf);
			// At the edge of the land that is being made, a leaf may never have been placed.
			if (distance < 1 || !leaves.hasProperty(LeavesBlock.DISTANCE) || !context.isAir(leaf.below()) || random.nextFloat() >= this.chance) {
				continue;
			}

			// Uneven, with gaps to walk through.
			int lowest = LOWEST + random.nextInt(3);
			BlockPos pos = leaf;
			for (int left = this.longest - random.nextInt(this.longest / 2 + 1); left > 0 && ++distance < LeavesBlock.DECAY_DISTANCE; left--) {
				pos = pos.below();
				if (pos.getY() < ground + lowest || !context.isAir(pos)) {
					break;
				}

				// The tree only counts for the leaves of its crown how far they are from the wood.
				context.setBlock(pos, leaves.setValue(LeavesBlock.DISTANCE, distance));
			}
		}
	}

	/** How far each leaf is from the wood, along other leaves. Further than vanilla allows it would fall. */
	private static Map<BlockPos, Integer> distances(final Context context) {
		Map<BlockPos, Integer> distances = new HashMap<>();
		context.leaves().forEach(leaf -> distances.put(leaf, LeavesBlock.DECAY_DISTANCE));
		Queue<BlockPos> next = new ArrayDeque<>(context.logs());
		context.logs().forEach(log -> distances.put(log, 0));
		while (!next.isEmpty()) {
			BlockPos pos = next.remove();
			int distance = distances.get(pos) + 1;
			for (Direction side : Direction.values()) {
				BlockPos beside = pos.relative(side);
				if (distances.getOrDefault(beside, 0) > distance) {
					distances.put(beside, distance);
					next.add(beside);
				}
			}
		}

		return distances;
	}
}
