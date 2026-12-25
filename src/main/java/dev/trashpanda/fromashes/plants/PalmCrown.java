package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.feature.TreeFeature;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacer;
import net.minecraft.world.level.levelgen.feature.foliageplacers.FoliagePlacerType;

/** Eight fronds that hang down at their ends. Every block touches the one before it, because leaves count their way to the trunk from side to side. */
final class PalmCrown extends FoliagePlacer {
	static final MapCodec<PalmCrown> CODEC = RecordCodecBuilder.mapCodec(instance -> foliagePlacerParts(instance).apply(instance, PalmCrown::new));
	static final FoliagePlacerType<PalmCrown> TYPE = new FoliagePlacerType<>(CODEC);
	/** Forward, sideways, up. */
	private static final int[][] STRAIGHT = {{1, 0, 0}, {2, 0, 0}, {3, 0, 0}, {3, 0, -1}, {4, 0, -1}};
	private static final int[][] SLANTING = {{1, 1, 0}, {2, 1, 0}, {2, 2, 0}, {2, 2, -1}};

	private PalmCrown(final IntProvider radius, final IntProvider offset) {
		super(radius, offset);
	}

	@Override
	protected FoliagePlacerType<?> type() {
		return TYPE;
	}

	@Override
	protected void createFoliage(final WorldGenLevel level, final FoliageSetter setter, final RandomSource random, final TreeFeature tree, final int treeHeight, final FoliageAttachment attachment, final int foliageHeight, final int leafRadius, final int offset) {
		BlockPos heart = attachment.pos().above(offset);
		tryPlaceLeaf(level, setter, random, tree, heart);
		tryPlaceLeaf(level, setter, random, tree, heart.above());
		for (Direction side : Direction.Plane.HORIZONTAL) {
			this.frond(level, setter, random, tree, heart, side, STRAIGHT);
			this.frond(level, setter, random, tree, heart, side, SLANTING);
		}
	}

	private void frond(final WorldGenLevel level, final FoliageSetter setter, final RandomSource random, final TreeFeature tree, final BlockPos heart, final Direction side, final int[][] shape) {
		for (int[] at : shape) {
			tryPlaceLeaf(level, setter, random, tree, heart.relative(side, at[0]).relative(side.getClockWise(), at[1]).above(at[2]));
		}
	}

	@Override
	public int foliageHeight(final RandomSource random, final int treeHeight, final TreeFeature tree) {
		return 2;
	}

	@Override
	protected boolean shouldSkipLocation(final RandomSource random, final int dx, final int y, final int dz, final int currentRadius, final boolean doubleTrunk) {
		return false;
	}
}
