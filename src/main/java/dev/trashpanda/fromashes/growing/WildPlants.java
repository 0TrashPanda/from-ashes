package dev.trashpanda.fromashes.growing;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import dev.trashpanda.fromashes.climate.Seasons;
import dev.trashpanda.fromashes.core.Ashes;
import dev.trashpanda.fromashes.core.AshesConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;

/** What you gather comes back: plants spread in spring, mushrooms in autumn, and leaves fall and rot. */
final class WildPlants {
	private static final TagKey<Block> SPRING = Ashes.blockTag("spreads_in_spring");
	private static final TagKey<Block> AUTUMN = Ashes.blockTag("spreads_in_autumn");
	private static final int SPREADS_ONE_IN = 6;
	private static final int REACH = 5;
	/** So that a meadow stays a meadow. */
	private static final int MOST_OF_A_KIND = 5;
	private static final int LEAVES_FALL_ONE_IN = 14;
	private static final int LEAVES_ROT_ONE_IN = 6;
	private static final int THICKEST_LITTER = 3;

	private WildPlants() {
	}

	static void tick(final ServerLevel level, final BlockPos column) {
		if (!AshesConfig.get().seasonalGrowth) {
			return;
		}

		RandomSource random = level.getRandom();
		SeasonTime time = Seasons.now(level);
		BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
		if (time.season() == Season.SPRING && random.nextInt(SPREADS_ONE_IN) == 0) {
			spread(level, ground, SPRING, random);
		} else if (time.season() == Season.AUTUMN && random.nextInt(SPREADS_ONE_IN) == 0) {
			spread(level, ground, AUTUMN, random);
		}

		litter(level, column, ground, time, random);
	}

	/** Copies a plant from nearby. Where nothing is left, nothing comes back. */
	static void spread(final ServerLevel level, final BlockPos ground, final TagKey<Block> kinds, final RandomSource random) {
		if (!level.getBlockState(ground).isAir() || !isSoil(level.getBlockState(ground.below())) || Growing.isTooCold(level, ground)) {
			return;
		}

		BlockPos near = ground.offset(random.nextIntBetweenInclusive(-REACH, REACH), 0, random.nextIntBetweenInclusive(-REACH, REACH));
		BlockState parent = level.getBlockState(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, near));
		if (!parent.is(kinds)) {
			return;
		}

		Block kind = parent.getBlock();
		int same = 0;
		for (BlockPos pos : BlockPos.betweenClosed(ground.offset(-REACH, -2, -REACH), ground.offset(REACH, 2, REACH))) {
			same += level.getBlockState(pos).is(kind) ? 1 : 0;
		}

		BlockState child = kind.defaultBlockState();
		if (same < MOST_OF_A_KIND && child.canSurvive(level, ground)) {
			level.setBlockAndUpdate(ground, child);
		}
	}

	private static void litter(final ServerLevel level, final BlockPos column, final BlockPos ground, final SeasonTime time, final RandomSource random) {
		BlockPos crown = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, column).below();
		if (crown.getY() <= ground.getY() || !level.getBlockState(crown).is(Foliage.SHEDS)) {
			return;
		}

		BlockState there = level.getBlockState(ground);
		if (Foliage.isFalling(level, crown)) {
			if (random.nextInt(LEAVES_FALL_ONE_IN) == 0) {
				drop(level, ground, there, random);
			}
		} else if (time.season() == Season.SPRING && there.is(Blocks.LEAF_LITTER) && random.nextInt(LEAVES_ROT_ONE_IN) == 0) {
			level.removeBlock(ground, false);
		}
	}

	private static void drop(final ServerLevel level, final BlockPos ground, final BlockState there, final RandomSource random) {
		if (there.is(Blocks.LEAF_LITTER)) {
			int amount = there.getValue(BlockStateProperties.SEGMENT_AMOUNT);
			if (amount < THICKEST_LITTER) {
				level.setBlockAndUpdate(ground, there.setValue(BlockStateProperties.SEGMENT_AMOUNT, amount + 1));
			}
		} else if (there.isAir() && isSoil(level.getBlockState(ground.below()))) {
			level.setBlockAndUpdate(ground, Blocks.LEAF_LITTER.defaultBlockState()
				.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.Plane.HORIZONTAL.getRandomDirection(random)));
		}
	}

	private static boolean isSoil(final BlockState state) {
		return state.is(BlockTags.DIRT) || state.is(Blocks.GRASS_BLOCK);
	}
}
