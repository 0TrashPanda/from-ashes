package dev.trashpanda.fromashes.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class DriftsTest {
	/** Half melted land has patches with few edges, not a board of squares. */
	@Test
	void snowKeepsInPatches() {
		int size = 256;
		int white = 0;
		int edges = 0;
		for (int x = 0; x < size; x++) {
			for (int z = 0; z < size; z++) {
				boolean here = Drifts.patch(x, z) > 0.0F;
				white += here ? 1 : 0;
				edges += here != Drifts.patch(x + 1, z) > 0.0F ? 1 : 0;
				edges += here != Drifts.patch(x, z + 1) > 0.0F ? 1 : 0;
			}
		}

		float part = white / (float) (size * size);
		assertTrue(part > 0.35F && part < 0.65F, part + " of the land is white");
		// Squares at random would have an edge at half of their sides.
		float edge = edges / (2.0F * size * size);
		assertTrue(edge < 0.15F, edge + " of the sides are edges");
	}
}
