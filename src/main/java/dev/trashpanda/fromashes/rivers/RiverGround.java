package dev.trashpanda.fromashes.rivers;

import dev.trashpanda.fromashes.geology.Geology;
import dev.trashpanda.fromashes.geology.GeologyBlocks;
import dev.trashpanda.fromashes.geology.Rock;
import dev.trashpanda.fromashes.land.RiverMap;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import org.jspecify.annotations.Nullable;

/** What a river leaves on its bed. Fast water washes the rock bare, slower water drops gravel, then sand, and mud and clay last. */
final class RiverGround {
	/** The same in every world, because it only makes patches. */
	private static final SimplexNoise PATCHES = new SimplexNoise(new LegacyRandomSource(7L));
	private static final double PATCH = 1.0 / 14.0;

	private RiverGround() {
	}

	/** Null is the bare rock. */
	static @Nullable BlockState bed(final Geology.Column column, final RiverMap.Water water, final int x, final int y, final int z, final boolean fall) {
		if (fall) {
			return null;
		}

		double patch = PATCHES.get(x * PATCH, z * PATCH);
		// Water at the edge is slower than in the middle.
		double speed = water.steep + 0.18 * Math.min(1.0, -water.edge / 3.0) + 0.16 * patch;
		if (speed > 0.55) {
			return null;
		}

		if (speed > 0.13) {
			return Blocks.GRAVEL.defaultBlockState();
		}

		Rock rock = column.rock(y);
		if (speed < -0.06) {
			return patch < -0.72 ? Blocks.CLAY.defaultBlockState() : GeologyBlocks.soil(rock).defaultBlockState();
		}

		// Basalt has no quartz in it, so it makes no sand.
		return rock == Rock.BASALT ? Blocks.GRAVEL.defaultBlockState() : Blocks.SAND.defaultBlockState();
	}
}
