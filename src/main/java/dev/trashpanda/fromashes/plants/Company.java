package dev.trashpanda.fromashes.plants;

import dev.trashpanda.fromashes.core.Ashes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;

/** Whether a tree stands alone or between others. */
final class Company {
	/** Where trees grow so close that they reach for the light. */
	private static final TagKey<Biome> THICK_WOODS = TagKey.create(Registries.BIOME, Ashes.id("thick_woods"));
	private static final int LOOKS = 8;
	/** Never further than one chunk away, or the land there may not be made yet. */
	private static final int NEAR = 6;
	private static final int FAR = 13;
	/** What is so much higher than the ground here is a tree, not a bush or a step. */
	private static final int AS_HIGH_AS_A_TREE = 4;
	/** So many of the looks see a tree next to a tree that has room enough. */
	private static final float A_FEW = 0.25F;
	private static final float ALL_AROUND = 0.75F;
	/** No two trees had the same youth. */
	private static final float LUCK = 0.5F;

	private Company() {
	}

	/** @return from 0 for alone in a field to 1 for closed in */
	static float of(final WorldGenLevel level, final BlockPos pos, final RandomSource random) {
		int trees = 0;
		int woods = 0;
		boolean made = level instanceof ServerLevel;
		for (int look = 0; look < LOOKS; look++) {
			float angle = look * Mth.TWO_PI / LOOKS;
			int x = pos.getX() + Math.round(Mth.cos(angle) * NEAR);
			int z = pos.getZ() + Math.round(Mth.sin(angle) * NEAR);
			trees += level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - pos.getY() >= AS_HIGH_AS_A_TREE ? 1 : 0;
			// While land is made the neighbours are not there yet, but it is known where there will be a wood.
			if (!made && (look & 1) == 0) {
				woods += level.getBiome(pos.offset(Math.round(Mth.cos(angle) * FAR), 0, Math.round(Mth.sin(angle) * FAR))).is(THICK_WOODS) ? 2 : 0;
			}
		}

		float around = Math.max(trees, woods) / (float) LOOKS;
		return Math.clamp((around - A_FEW) / (ALL_AROUND - A_FEW) + (random.nextFloat() - 0.5F) * LUCK, 0.0F, 1.0F);
	}
}
