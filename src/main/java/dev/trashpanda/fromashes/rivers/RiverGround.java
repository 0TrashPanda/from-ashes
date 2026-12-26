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
	/** How steep the river is, for what stays on its shore. */
	private static final double FAST = 0.3;
	private static final double MIDDLING = 0.1;
	private static final double SLOW = -0.03;
	private static final double WIDEST = 5.5;

	private RiverGround() {
	}

	/** What lies beside the water, which floods wash clean: stones, gravel, sand or mud. Null where plants grow down to the water. */
	static @Nullable BlockState bank(final Geology.Column column, final RiverMap.Water water, final int x, final int y, final int z) {
		double wide = PATCHES.get(x / 11.0 + 300.0, z / 11.0);
		double ragged = PATCHES.get(x / 3.5, z / 3.5 + 300.0);
		// Great rivers have wide shores, a rill a stone here and there.
		double shore = (1.3 + 0.5 * water.half) * (0.9 + 0.8 * wide) + 0.7 * ragged;
		// Hardly anywhere it is grass all along.
		shore = Math.max(shore, ragged > 0.05 ? 1.4 : 0.0);
		if (water.edge > Math.min(shore, WIDEST)) {
			return null;
		}

		double speed = water.steep + 0.22 * PATCHES.get(x * PATCH + 90.0, z * PATCH);
		Rock rock = column.rock(y);
		if (speed > FAST) {
			// Washed down to the rock, with stones in the corners.
			return ragged > 0.15 ? Blocks.GRAVEL.defaultBlockState() : GeologyBlocks.ground(column, y);
		}

		BlockState soil = GeologyBlocks.soil(rock).defaultBlockState();
		BlockState sand = Blocks.SAND.defaultBlockState();
		BlockState gravel = Blocks.GRAVEL.defaultBlockState();
		boolean slow = speed < SLOW;
		return switch (rock) {
			// Falls apart into sand, wherever the water is.
			case SANDSTONE -> slow && ragged > 0.5 ? soil : speed > MIDDLING && ragged > 0.45 ? gravel : sand;
			// Coarse sand between its stones.
			case GRANITE -> slow ? ragged > 0.2 ? soil : sand : speed > MIDDLING || ragged > 0.1 ? gravel : sand;
			// Makes no sand: pebbles, and clay and mud where it is quiet.
			case LIMESTONE -> slow ? ragged > 0.55 ? Blocks.CLAY.defaultBlockState() : ragged < -0.2 ? Blocks.MUD.defaultBlockState() : soil : ragged < -0.5 ? soil : gravel;
			case BASALT -> slow ? ragged > 0.2 ? Blocks.MUD.defaultBlockState() : soil : gravel;
		};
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
