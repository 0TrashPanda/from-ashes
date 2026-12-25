package dev.trashpanda.fromashes.plants;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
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

/** A straight trunk with a few short boughs near its top, each with a smaller crown of its own. */
final class BranchingTrunk extends TrunkPlacer {
	static final MapCodec<BranchingTrunk> CODEC = RecordCodecBuilder.mapCodec(instance -> trunkPlacerParts(instance).and(instance.group(
		IntProviders.codec(0, 4).fieldOf("boughs").forGetter(trunk -> trunk.boughs),
		IntProviders.codec(1, 4).fieldOf("reach").forGetter(trunk -> trunk.reach),
		Codec.BOOL.optionalFieldOf("great", false).forGetter(trunk -> trunk.great)
	)).apply(instance, BranchingTrunk::new));
	static final TrunkPlacerType<BranchingTrunk> TYPE = new TrunkPlacerType<>(CODEC);
	/** Below this a bough would be in the way of whoever walks there. */
	private static final int LOWEST = 2;

	private final IntProvider boughs;
	private final IntProvider reach;
	/** Two blocks wide, as four saplings that grew together. */
	private final boolean great;

	private BranchingTrunk(final int baseHeight, final int heightRandA, final int heightRandB, final IntProvider boughs, final IntProvider reach, final boolean great) {
		super(baseHeight, heightRandA, heightRandB);
		this.boughs = boughs;
		this.reach = reach;
		this.great = great;
	}

	@Override
	protected TrunkPlacerType<?> type() {
		return TYPE;
	}

	@Override
	public List<FoliagePlacer.FoliageAttachment> placeTrunk(final WorldGenLevel level, final BiConsumer<BlockPos, BlockState> setter, final RandomSource random, final int treeHeight, final BlockPos origin, final TreeFeature tree) {
		int wide = this.great ? 1 : 0;
		for (BlockPos foot : BlockPos.betweenClosed(origin, origin.offset(wide, 0, wide))) {
			placeBelowTrunkBlock(level, setter, random, foot.below(), tree);
			for (int y = 0; y < treeHeight; y++) {
				this.placeLog(level, setter, random, foot.above(y), tree);
			}
		}

		List<FoliagePlacer.FoliageAttachment> crowns = new ArrayList<>();
		crowns.add(new FoliagePlacer.FoliageAttachment(origin.above(treeHeight), 0, this.great));
		int first = random.nextInt(4);
		for (int bough = this.boughs.sample(random); bough > 0; bough--) {
			int y = Math.max(LOWEST, treeHeight - 1 - random.nextInt(3));
			if (y >= treeHeight) {
				break;
			}

			// Each to another side.
			Direction side = Direction.from2DDataValue(first + bough);
			BlockPos from = origin.offset(this.great ? side.getStepX() == 0 ? random.nextInt(2) : Math.max(0, side.getStepX()) : 0, y, this.great ? side.getStepZ() == 0 ? random.nextInt(2) : Math.max(0, side.getStepZ()) : 0);
			BlockPos end = null;
			for (int out = this.reach.sample(random), at = 1; at <= out; at++) {
				BlockPos pos = from.relative(side, at);
				if (!this.placeLog(level, setter, random, pos, tree, state -> state.trySetValue(RotatedPillarBlock.AXIS, side.getAxis()))) {
					break;
				}

				end = pos;
			}

			if (end != null) {
				crowns.add(new FoliagePlacer.FoliageAttachment(end.above(), -1, false));
			}
		}

		return crowns;
	}
}
