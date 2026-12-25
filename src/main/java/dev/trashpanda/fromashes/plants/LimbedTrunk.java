package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.ConstantInt;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.util.valueproviders.IntProviders;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacer;
import net.minecraft.world.level.levelgen.feature.trunkplacers.TrunkPlacerType;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * A trunk with limbs all the way up its crown, each with leaves of its own at its end. How long they are from the lowest to the highest
 * gives the crown its outline, and how they rise its character: up for an ash, level for an oak, over and down for a willow.
 * Alone in the open a tree is low and wide. Between others it is taller, with a bare trunk and short limbs.
 */
final class LimbedTrunk extends TrunkPlacer {
	static final MapCodec<LimbedTrunk> CODEC = RecordCodecBuilder.mapCodec(instance -> trunkPlacerParts(instance).and(instance.group(
		Limbs.CODEC.fieldOf("limbs").forGetter(trunk -> trunk.limbs),
		Codec.intRange(0, 12).optionalFieldOf("taller_among_trees", 0).forGetter(trunk -> trunk.taller),
		Codec.floatRange(0.0F, 1.0F).fieldOf("bare").forGetter(trunk -> trunk.bare),
		Codec.floatRange(0.0F, 1.0F).fieldOf("bare_among_trees").forGetter(trunk -> trunk.bareAmongTrees),
		IntProviders.codec(1, 4).optionalFieldOf("feet", ConstantInt.of(1)).forGetter(trunk -> trunk.feet),
		Codec.floatRange(0.0F, 1.0F).optionalFieldOf("bends", 0.0F).forGetter(trunk -> trunk.bends),
		Codec.floatRange(0.0F, 1.0F).optionalFieldOf("forks", 0.0F).forGetter(trunk -> trunk.forks),
		Codec.BOOL.optionalFieldOf("great", false).forGetter(trunk -> trunk.great)
	)).apply(instance, LimbedTrunk::new));
	static final TrunkPlacerType<LimbedTrunk> TYPE = new TrunkPlacerType<>(CODEC);
	/** Below this a limb would be in the way of whoever walks there. */
	private static final int LOWEST = 2;
	/** Each limb is turned this far from the one below it, so that none lies over another. */
	private static final float GOLDEN_ANGLE = 2.39996F;
	private static final float SHORTER_AMONG_TREES = 0.35F;
	/** One of a few trunks steps outwards every so many blocks. */
	private static final int LEANS_EVERY = 4;
	/** A tree that bends as often as this is twisted, and others only have a bow in them. */
	private static final float OFTEN = 0.2F;
	/** Along a long limb there are leaves every so many blocks. */
	private static final int LEAFY = 3;
	private static final Direction[] AROUND = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

	/**
	 * @param count   how many
	 * @param lengths from the lowest to the highest, evenly spread over the crown
	 * @param rise    how far up one goes with each step outwards, from the trunk to its end
	 * @param crooked how much it turns with each step
	 */
	record Limbs(IntProvider count, List<Float> lengths, List<Float> rise, float crooked) {
		static final Codec<Limbs> CODEC = RecordCodecBuilder.create(instance -> instance.group(
			IntProviders.codec(0, 24).fieldOf("count").forGetter(Limbs::count),
			ExtraCodecs.nonEmptyList(Codec.floatRange(0.0F, 8.0F).listOf()).fieldOf("lengths").forGetter(Limbs::lengths),
			ExtraCodecs.nonEmptyList(Codec.floatRange(-2.0F, 4.0F).listOf()).fieldOf("rise").forGetter(Limbs::rise),
			Codec.floatRange(0.0F, 2.0F).optionalFieldOf("crooked", 0.0F).forGetter(Limbs::crooked)
		).apply(instance, Limbs::new));

		/** @param at from 0 for the first number to 1 for the last */
		private static float between(final List<Float> numbers, final float at) {
			float place = Math.clamp(at, 0.0F, 1.0F) * (numbers.size() - 1);
			int first = Math.min((int) place, Math.max(0, numbers.size() - 2));
			return Mth.lerp(place - first, numbers.get(first), numbers.get(Math.min(first + 1, numbers.size() - 1)));
		}
	}

	private final Limbs limbs;
	private final int taller;
	private final float bare;
	private final float bareAmongTrees;
	private final IntProvider feet;
	private final float bends;
	private final float forks;
	private final boolean great;

	/**
	 * @param taller how many blocks it is taller in a thick wood
	 * @param bare   the share of the trunk below the lowest limb
	 * @param feet   how many trunks come out of the ground
	 * @param bends  how often the trunk steps aside, for each block of height
	 * @param forks  how often it has a second top
	 * @param great  two blocks wide
	 */
	private LimbedTrunk(final int baseHeight, final int heightRandA, final int heightRandB, final Limbs limbs, final int taller, final float bare, final float bareAmongTrees, final IntProvider feet, final float bends, final float forks, final boolean great) {
		super(baseHeight, heightRandA, heightRandB);
		this.limbs = limbs;
		this.taller = taller;
		this.bare = bare;
		this.bareAmongTrees = bareAmongTrees;
		this.feet = feet;
		this.bends = bends;
		this.forks = forks;
		this.great = great;
	}

	@Override
	protected TrunkPlacerType<?> type() {
		return TYPE;
	}

	@Override
	public List<FoliagePlacer.FoliageAttachment> placeTrunk(final WorldGenLevel level, final BiConsumer<BlockPos, BlockState> setter, final RandomSource random, final int treeHeight, final BlockPos origin, final TreeFeature tree) {
		Growing grown = new Growing(level, setter, random, tree, new ArrayList<>());
		float crowded = Company.of(level, origin, random);
		int height = treeHeight + Math.round(this.taller * crowded);
		float size = Math.min(1.25F, treeHeight / (this.baseHeight + (this.heightRandA + this.heightRandB) / 2.0F)) * (1.0F - SHORTER_AMONG_TREES * crowded);
		float bare = Mth.lerp(crowded, this.bare, this.bareAmongTrees);
		float turn = random.nextFloat() * Mth.TWO_PI;
		int feet = this.great ? 1 : this.feet.sample(random);
		int count = Math.max(1, Math.round(this.limbs.count.sample(random) / (float) feet));
		int first = random.nextInt(AROUND.length);
		for (int foot = 0; foot < feet; foot++) {
			// The others stand around the first, and lean away from it.
			BlockPos root = foot == 0 ? origin : origin.relative(AROUND[(first + foot) % AROUND.length]);
			if (foot > 0 && (!level.getBlockState(root.below()).isSolidRender() || !this.validTreePos(level, root))) {
				continue;
			}

			float leans = foot == 0 ? turn : (float) Math.atan2(root.getZ() - origin.getZ(), root.getX() - origin.getX());
			this.grow(grown, root, foot == 0 ? height : Math.max(3, height - 1 - random.nextInt(2)), bare, count, size, turn + foot, leans, foot > 0);
		}

		return grown.crowns;
	}

	private record Growing(WorldGenLevel level, BiConsumer<BlockPos, BlockState> setter, RandomSource random, TreeFeature tree, List<FoliagePlacer.FoliageAttachment> crowns) {
	}

	private boolean log(final Growing grown, final BlockPos pos, final Direction.Axis axis) {
		return Company.isKnown(grown.level, pos) && this.placeLog(grown.level, grown.setter, grown.random, pos, grown.tree, state -> state.trySetValue(RotatedPillarBlock.AXIS, axis));
	}

	private void grow(final Growing grown, final BlockPos root, final int height, final float bare, final int count, final float size, final float turn, final float leans, final boolean aside) {
		RandomSource random = grown.random;
		int wide = this.great ? 1 : 0;
		for (BlockPos foot : BlockPos.betweenClosed(root, root.offset(wide, 0, wide))) {
			placeBelowTrunkBlock(grown.level, grown.setter, random, foot.below(), grown.tree);
		}

		// Where the middle of the trunk is at each height.
		List<BlockPos> trunk = new ArrayList<>();
		float x = 0.0F;
		float z = 0.0F;
		float heading = leans;
		int bent = 0;
		for (int y = 0; y < height; y++) {
			if (y > bent + 2 && (aside && y % LEANS_EVERY == 0 || random.nextFloat() < this.bends)) {
				bent = this.bends > OFTEN ? y - 2 : y;
				x += Mth.cos(heading);
				z += Mth.sin(heading);
				// A bent trunk comes back again, one that leans does not.
				heading = aside ? heading : heading + Mth.PI * (0.6F + 0.8F * random.nextFloat());
			}

			BlockPos middle = root.offset(Math.round(x), y, Math.round(z));
			boolean placed = false;
			for (BlockPos pos : BlockPos.betweenClosed(middle, middle.offset(wide, 0, wide))) {
				placed |= this.log(grown, pos, Direction.Axis.Y);
			}

			if (!placed && y > 0) {
				break;
			}

			trunk.add(middle);
		}

		int top = trunk.size() - 1;
		grown.crowns.add(new FoliagePlacer.FoliageAttachment(trunk.get(top).above(), 0, this.great));
		if (top < LOWEST) {
			// Something was in its way. A limb from here would lie on the ground.
			return;
		}

		int lowest = Math.min(top, Math.max(LOWEST, Math.round(bare * height)));
		if (random.nextFloat() < this.forks) {
			this.fork(grown, trunk.get(lowest), turn, height - lowest - 1 - random.nextInt(2));
		}

		for (int limb = 0; limb < count; limb++) {
			float up = count == 1 ? 0.5F : limb / (float) (count - 1);
			int y = Math.min(top, lowest + Math.round(up * (top - lowest)));
			float length = Limbs.between(this.limbs.lengths, up) * size * (0.8F + 0.4F * random.nextFloat());
			this.limb(grown, trunk.get(y), turn + limb * GOLDEN_ANGLE + (random.nextFloat() - 0.5F) * 0.7F, Math.round(length));
		}
	}

	/** A second trunk that goes up beside the first. */
	private void fork(final Growing grown, final BlockPos from, final float heading, final int length) {
		BlockPos last = from;
		for (int up = 1; up <= length; up++) {
			float out = 0.7F + 0.45F * up;
			BlockPos pos = from.offset(Math.round(Mth.cos(heading) * out), up, Math.round(Mth.sin(heading) * out));
			if (!this.log(grown, pos, Direction.Axis.Y)) {
				break;
			}

			last = pos;
		}

		if (!last.equals(from)) {
			grown.crowns.add(new FoliagePlacer.FoliageAttachment(last.above(), 0, false));
		}
	}

	private void limb(final Growing grown, final BlockPos from, final float turned, final int length) {
		float heading = turned;
		float x = this.great ? Mth.cos(heading) > 0.0F ? 1.0F : 0.0F : 0.0F;
		float y = 0.0F;
		float z = this.great ? Mth.sin(heading) > 0.0F ? 1.0F : 0.0F : 0.0F;
		BlockPos last = from.offset(Math.round(x), 0, Math.round(z));
		int leafless = 0;
		int out = 0;
		while (out < length) {
			float rise = Limbs.between(this.limbs.rise, length == 1 ? 0.0F : out / (float) (length - 1));
			// Steep ones go up by one block at a time too, or there would be holes in them.
			float step = 1.0F / Math.max(1.0F, Math.abs(rise));
			x += Mth.cos(heading) * step;
			y += rise * step;
			z += Mth.sin(heading) * step;
			out++;
			heading += (grown.random.nextFloat() - 0.5F) * this.limbs.crooked;
			BlockPos pos = from.offset(Math.round(x), Math.round(y), Math.round(z));
			if (pos.equals(last)) {
				continue;
			}

			if (!this.log(grown, pos, Math.abs(rise) > 1.0F ? Direction.Axis.Y : Math.abs(Mth.cos(heading)) > 0.7F ? Direction.Axis.X : Direction.Axis.Z)) {
				break;
			}

			last = pos;
			if (++leafless == LEAFY && length - out > 1) {
				grown.crowns.add(new FoliagePlacer.FoliageAttachment(pos.above(), -1, false));
				leafless = 0;
			}
		}

		if (out > 0) {
			grown.crowns.add(new FoliagePlacer.FoliageAttachment(last.above(), 0, false));
		}
	}
}
