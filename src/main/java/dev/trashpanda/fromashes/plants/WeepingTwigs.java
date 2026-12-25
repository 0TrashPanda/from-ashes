package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecorator;
import net.minecraft.world.level.levelgen.feature.treedecorators.TreeDecoratorType;

import java.util.List;

/** A curtain of long twigs around a tree, each of another length, with gaps in it to look and to walk through. */
final class WeepingTwigs extends TreeDecorator {
	static final MapCodec<WeepingTwigs> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
		BlockState.CODEC.fieldOf("twigs").forGetter(weeping -> weeping.twigs),
		Codec.floatRange(0.0F, 1.0F).fieldOf("chance").forGetter(weeping -> weeping.chance),
		Codec.intRange(1, 16).fieldOf("shortest").forGetter(weeping -> weeping.shortest),
		Codec.intRange(1, 16).fieldOf("longest").forGetter(weeping -> weeping.longest)
	).apply(instance, WeepingTwigs::new));
	static final TreeDecoratorType<WeepingTwigs> TYPE = new TreeDecoratorType<>(CODEC);
	/** Nearer to the trunk than this share of the crown nothing hangs, so there is room under the tree. */
	private static final float OUTSIDE = 0.55F;
	private static final int GAPS = 3;
	/** Half as wide as a gap is, as an angle. */
	private static final float GAP = 0.22F;

	private final BlockState twigs;
	private final float chance;
	private final int shortest;
	private final int longest;

	/** @param chance for each place at the outside of the crown where one can hang */
	private WeepingTwigs(final BlockState twigs, final float chance, final int shortest, final int longest) {
		this.twigs = twigs;
		this.chance = chance;
		this.shortest = shortest;
		this.longest = longest;
	}

	@Override
	protected TreeDecoratorType<?> type() {
		return TYPE;
	}

	@Override
	public void place(final Context context) {
		if (context.logs().isEmpty() || context.leaves().isEmpty()) {
			return;
		}

		RandomSource random = context.random();
		BlockPos foot = context.logs().getFirst();
		for (BlockPos log : context.logs()) {
			foot = log.getY() < foot.getY() ? log : foot;
		}

		double reach = 0.0;
		for (BlockPos leaf : context.leaves()) {
			reach = Math.max(reach, away(foot, leaf));
		}

		float[] gaps = new float[GAPS];
		for (int gap = 0; gap < GAPS; gap++) {
			gaps[gap] = random.nextFloat() * Mth.TWO_PI;
		}

		for (BlockPos leaf : List.copyOf(context.leaves())) {
			if (away(foot, leaf) < OUTSIDE * reach || random.nextFloat() >= this.chance || isGap(gaps, foot, leaf)) {
				continue;
			}

			int length = 0;
			int longest = random.nextIntBetweenInclusive(this.shortest, this.longest);
			while (length < longest && context.isAir(leaf.below(length + 1))) {
				length++;
			}

			// It ends above the ground or the water, one higher than the other.
			if (length < longest) {
				length -= 1 + random.nextInt(2);
			}

			for (int down = 1; down <= length; down++) {
				context.setBlock(leaf.below(down), this.twigs);
			}
		}
	}

	private static double away(final BlockPos foot, final BlockPos leaf) {
		return Math.sqrt(Mth.square(leaf.getX() - foot.getX()) + Mth.square(leaf.getZ() - foot.getZ()));
	}

	private static boolean isGap(final float[] gaps, final BlockPos foot, final BlockPos leaf) {
		double angle = Math.atan2(leaf.getZ() - foot.getZ(), leaf.getX() - foot.getX());
		for (float gap : gaps) {
			if (Math.abs(Math.IEEEremainder(angle - gap, Mth.TWO_PI)) < GAP) {
				return true;
			}
		}

		return false;
	}
}
