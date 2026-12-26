package dev.trashpanda.fromashes.youngtrees;

import com.mojang.serialization.MapCodec;
import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.jspecify.annotations.Nullable;

/** A young tree grows near its parents. So every forest has its own kinds, also in the biomes of other mods, and open land has none. */
record YoungTreeFeature() implements Feature {
	static final MapCodec<YoungTreeFeature> CODEC = MapCodec.unit(new YoungTreeFeature());
	/** How far a seed gets. Less than a chunk, so that all of it is there while the world is made. */
	private static final int SEEDS_FALL = 10;
	private static final int LOOKS = 6;
	private static final int APART = 2;
	/** Saplings of trees that only stand by the water. Their seeds fall further than that, but come to nothing. */
	private static final TagKey<Block> STANDS_BY_WATER = Ashes.blockTag("stands_by_water");
	/** As for the tall ones, in their placed features. */
	private static final int WATER_NEAR = 4;
	private static final int WATER_BELOW = 3;
	/** Under tall trees most of them do not get enough light. */
	private static final float DIES_IN_THE_SHADE = 0.65F;

	@Override
	public MapCodec<YoungTreeFeature> codec() {
		return CODEC;
	}

	@Override
	public boolean place(final WorldGenLevel level, final ChunkGenerator generator, final RandomSource random, final BlockPos pos) {
		boolean shaded = level.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) > pos.getY();
		if (shaded && random.nextFloat() < DIES_IN_THE_SHADE || !level.getBlockState(pos).canBeReplaced() || !level.getFluidState(pos).isEmpty()) {
			return false;
		}

		YoungTree kind = parent(level, random, pos);
		return kind != null && kind.sapling().defaultBlockState().canSurvive(level, pos) && hasRoom(level, pos) && hasWater(level, pos, kind) && YoungTrees.place(level, pos, kind, random, false);
	}

	private static @Nullable YoungTree parent(final WorldGenLevel level, final RandomSource random, final BlockPos pos) {
		BlockPos.MutableBlockPos crown = new BlockPos.MutableBlockPos();
		for (int look = 0; look < LOOKS; look++) {
			int x = pos.getX() + random.nextIntBetweenInclusive(-SEEDS_FALL, SEEDS_FALL);
			int z = pos.getZ() + random.nextIntBetweenInclusive(-SEEDS_FALL, SEEDS_FALL);
			YoungTree kind = YoungTree.of(level.getBlockState(crown.set(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1, z)));
			if (kind != null) {
				return kind;
			}
		}

		return null;
	}

	private static boolean hasRoom(final WorldGenLevel level, final BlockPos pos) {
		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-APART, 0, -APART), pos.offset(APART, 1, APART))) {
			if (level.getBlockState(near).is(BlockTags.PREVENTS_NEARBY_LEAF_DECAY)) {
				return false;
			}
		}

		return true;
	}

	private static boolean hasWater(final WorldGenLevel level, final BlockPos pos, final YoungTree kind) {
		if (!kind.sapling().defaultBlockState().is(STANDS_BY_WATER)) {
			return true;
		}

		for (BlockPos near : BlockPos.betweenClosed(pos.offset(-WATER_NEAR, -WATER_BELOW, -WATER_NEAR), pos.offset(WATER_NEAR, 0, WATER_NEAR))) {
			if (level.getFluidState(near).is(FluidTags.WATER)) {
				return true;
			}
		}

		return false;
	}
}
