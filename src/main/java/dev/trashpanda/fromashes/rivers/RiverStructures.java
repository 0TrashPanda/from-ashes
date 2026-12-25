package dev.trashpanda.fromashes.rivers;

import dev.trashpanda.fromashes.land.Land;
import dev.trashpanda.fromashes.land.LandGeneration;
import dev.trashpanda.fromashes.land.RiverMap;
import net.minecraft.world.level.levelgen.GenerationStep;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.jspecify.annotations.Nullable;

/** Keeps buildings out of rivers. After an idea of Rivers and Streams (MIT, LegendarySpy), see THIRD_PARTY.md. */
public final class RiverStructures {
	/** A building may lose this much of its ground, such as a corner over the bank. */
	private static final double MOST = 0.1;

	private RiverStructures() {
	}

	public static @Nullable StructureStart keepDry(final @Nullable StructureStart start, final RandomState random) {
		if (start == null || start.getStructure().step() != GenerationStep.Decoration.SURFACE_STRUCTURES) {
			return start;
		}

		Land land = LandGeneration.of(random);
		for (StructurePiece piece : start.getPieces()) {
			if (standsInWater(piece.getBoundingBox(), land)) {
				return null;
			}
		}

		return start;
	}

	private static boolean standsInWater(final BoundingBox box, final Land land) {
		int wet = 0;
		for (int x = box.minX(); x <= box.maxX(); x++) {
			for (int z = box.minZ(); z <= box.maxZ(); z++) {
				RiverMap.Water water = land.water(x, z);
				wet += water != null && water.depth > 0 && box.maxY() >= water.level - water.depth ? 1 : 0;
			}
		}

		return wet > MOST * box.getXSpan() * box.getZSpan();
	}
}
