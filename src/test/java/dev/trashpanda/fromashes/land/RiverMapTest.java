package dev.trashpanda.fromashes.land;

import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RiverMapTest {
	private static final long[] SEEDS = {42L, 7L, 1234L};
	private static final int STEP = 4;
	private static final int CELLS = 3072;
	private static final int HALF = CELLS * STEP / 2;

	private static Land land(final long seed) {
		return new Land(seed, 1.0, 1.0, true);
	}

	/** Goes up every river from the sea and the edge of the square, and keeps how long the way was. */
	private static final class Survey {
		private final int[] level = new int[CELLS * CELLS];
		private final int[] way = new int[CELLS * CELLS];

		private Survey(final Land land) {
			boolean[] sea = new boolean[this.level.length];
			IntStream.range(0, CELLS).parallel().forEach(j -> {
				for (int i = 0; i < CELLS; i++) {
					Land.Place place = land.at(i * STEP - HALF, j * STEP - HALF);
					boolean wet = place.water != null && place.water.edge < 3.0;
					this.level[j * CELLS + i] = wet ? place.water.level : Integer.MIN_VALUE;
					sea[j * CELLS + i] = land.dry(i * STEP - HALF, j * STEP - HALF).height < Land.SEA;
				}
			});
			Arrays.fill(this.way, Integer.MAX_VALUE);
			ArrayDeque<Integer> next = new ArrayDeque<>();
			for (int at = 0; at < this.way.length; at++) {
				boolean edge = at % CELLS == 0 || at % CELLS == CELLS - 1 || at < CELLS || at >= this.way.length - CELLS;
				if (sea[at] || edge && this.level[at] != Integer.MIN_VALUE) {
					this.way[at] = 0;
					next.add(at);
				}
			}

			while (!next.isEmpty()) {
				int at = next.poll();
				for (int dj = -1; dj <= 1; dj++) {
					for (int di = -1; di <= 1; di++) {
						int i = at % CELLS + di;
						int j = at / CELLS + dj;
						int other = j * CELLS + i;
						if (i >= 0 && j >= 0 && i < CELLS && j < CELLS && this.level[other] != Integer.MIN_VALUE && this.way[other] == Integer.MAX_VALUE) {
							this.way[other] = this.way[at] + STEP;
							next.add(other);
						}
					}
				}
			}
		}
	}

	@Test
	void riversRunFromTheMountainsToTheSea() {
		for (long seed : SEEDS) {
			Survey survey = new Survey(land(seed));
			int longest = 0;
			int highest = 0;
			int wet = 0;
			int lost = 0;
			for (int at = 0; at < survey.way.length; at++) {
				if (survey.level[at] != Integer.MIN_VALUE) {
					wet++;
					lost += survey.way[at] == Integer.MAX_VALUE ? 1 : 0;
					longest = survey.way[at] == Integer.MAX_VALUE ? longest : Math.max(longest, survey.way[at]);
					highest = Math.max(highest, survey.level[at]);
				}
			}

			assertEquals(0, lost, "river that does not reach the sea, of " + wet);
			assertTrue(longest > 3_000, "the longest river has " + longest + " blocks");
			assertTrue(highest > 180, "the highest water is at " + highest);
		}
	}

	/** Chunks are made in any order, by many threads, and must always meet the same river. */
	@Test
	void theOrderOfAskingDoesNotMatter() {
		Land once = land(42L);
		Land again = land(42L);
		int[][] places = IntStream.range(0, 40_000).mapToObj(i -> new int[]{i % 200 * 83 - 8300, i / 200 * 83 - 8300}).toArray(int[][]::new);
		RiverMap.Water[] first = new RiverMap.Water[places.length];
		for (int i = 0; i < places.length; i++) {
			first[i] = once.water(places[i][0], places[i][1]);
		}

		IntStream.range(0, places.length).parallel().map(i -> places.length - 1 - i).forEach(i -> {
			RiverMap.Water water = again.water(places[i][0], places[i][1]);
			assertEquals(first[i] == null, water == null);
			if (water != null) {
				assertEquals(first[i].edge, water.edge);
				assertEquals(first[i].level, water.level);
			}
		});
	}

	/** Two maps that start at other squares look at other parts of the net. Along the seams they have to find the same. */
	@Test
	void riversCrossTheSeamsOfTheMap() {
		for (long seed : SEEDS) {
			Land land = land(seed);
			for (int seam = -1; seam <= 1; seam++) {
				for (int along = -9000; along < 9000; along += 3) {
					same(land, seam * 8192, along, 1, 0);
					same(land, along, seam * 8192, 0, 1);
				}
			}
		}
	}

	private static void same(final Land land, final int x, final int z, final int dx, final int dz) {
		// The map is bent, so its seam is somewhere within a hundred blocks.
		RiverMap.Water before = land.water(x - 100 * dx, z - 100 * dz);
		for (int i = -99; i <= 100; i++) {
			RiverMap.Water water = land.water(x + i * dx, z + i * dz);
			if (before != null && before.edge < 100.0) {
				assertNotNull(water);
				// In the water itself another arm may take over.
				assertEquals(Math.max(0.0, before.edge), Math.max(0.0, water.edge), 4.0, "at " + x + " " + z + " " + i);
			}

			before = water;
		}
	}

	@Test
	void waterStaysInItsBed() {
		for (long seed : SEEDS) {
			Land land = land(seed);
			IntStream.range(0, 900).parallel().forEach(j -> {
				for (int i = 0; i < 900; i++) {
					Land.Place place = land.at(i * 13 - 5850, j * 13 - 5850);
					if (place.water != null && place.water.edge > 0.0 && place.water.edge < 3.0 && place.water.level > RiverMap.SEA_TOP) {
						assertTrue(place.height > place.water.level, "ground at " + place.height + " beside water at " + place.water.level);
					}
				}
			});
		}
	}
}
