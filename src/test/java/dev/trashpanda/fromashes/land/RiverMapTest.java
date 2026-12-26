package dev.trashpanda.fromashes.land;

import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Works out so much land that its tests run side by side. */
@Execution(ExecutionMode.CONCURRENT)
class RiverMapTest {
	private static final long[] SEEDS = {42L, 7L, 1234L};
	private static final int STEP = 4;
	private static final int CELLS = 3072;
	private static final int HALF = CELLS * STEP / 2;
	private static final int POND = 250_000;

	private static Land land(final long seed) {
		return new Land(seed, 1.0, 1.0);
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
					sea[j * CELLS + i] = land.dry(i * STEP - HALF, j * STEP - HALF).height < Land.SEA - 1.5;
				}
			});
			withoutPonds(sea);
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

	/** A river that ends in a hollow of the land has not reached the sea. */
	private static void withoutPonds(final boolean[] sea) {
		boolean[] seen = new boolean[sea.length];
		int[] found = new int[sea.length];
		for (int start = 0; start < sea.length; start++) {
			if (!sea[start] || seen[start]) {
				continue;
			}

			int count = 0;
			boolean edge = false;
			found[count++] = start;
			seen[start] = true;
			for (int o = 0; o < count; o++) {
				int i = found[o] % CELLS;
				int j = found[o] / CELLS;
				edge |= i == 0 || j == 0 || i == CELLS - 1 || j == CELLS - 1;
				for (int[] side : new int[][]{{-1, 0}, {1, 0}, {0, -1}, {0, 1}}) {
					int other = (j + side[1]) * CELLS + i + side[0];
					if (i + side[0] >= 0 && i + side[0] < CELLS && j + side[1] >= 0 && j + side[1] < CELLS && sea[other] && !seen[other]) {
						seen[other] = true;
						found[count++] = other;
					}
				}
			}

			if (!edge && count * STEP * STEP < POND) {
				for (int o = 0; o < count; o++) {
					sea[found[o]] = false;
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

	/** Where two rivers meet, the higher one has to come down before they touch. Otherwise its whole side would be a wall of water. */
	@Test
	void noRiverStandsOverAnother() {
		for (long seed : SEEDS) {
			Land land = land(seed);
			int[] walls = new int[41];
			IntStream.range(0, CELLS).parallel().forEach(j -> {
				for (int i = 0; i < CELLS; i++) {
					int x = i * STEP - HALF;
					int z = j * STEP - HALF;
					RiverMap.Water here = land.water(x, z);
					if (here == null || here.edge > 0.0) {
						continue;
					}

					for (int side = 0; side < 2; side++) {
						RiverMap.Water next = land.water(x + side, z + 1 - side);
						if (next != null && next.edge <= 0.0) {
							RiverMap.Water upper = here.level > next.level ? here : next;
							double across = (side == 1 ? upper.flowX : upper.flowZ) * (upper == here ? 1.0 : -1.0);
							int fall = across > 0.4 ? 0 : Math.min(40, Math.abs(here.level - next.level));
							synchronized (walls) {
								walls[fall]++;
							}
						}
					}
				}
			});
			assertEquals(0, Arrays.stream(walls, 4, walls.length).sum(), "water that stands over other water, by height " + Arrays.toString(walls));
		}
	}

	/** The small bumps of the ground make a marsh of the shallow sea. A river that ended there stopped in the middle of the land. */
	@Test
	void riversCrossTheShallowsToDeepWater() {
		Land land = land(new XoroshiroRandomSource(-6516386633166574813L).forkPositional().fromHashOf("from-ashes:land").forkPositional().at(0, 0, 0).nextLong());
		assertTrue(land.dry(-250, 1129).height < Land.SEA && land.dry(-250, 1129).height > Land.SEA - 7.0, "not in the shallows");
		assertTrue(IntStream.range(1000, 1250).anyMatch(z -> {
			RiverMap.Water water = land.water(-250, z);
			return water != null && water.depth > 0;
		}), "the river ends before the deep sea");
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

	/** It springs on the slope and not at the bottom of a pit. */
	@Test
	void smallStreamsLieShallow() {
		Land land = new Land(1225L, 1.0, 1.0);
		int streams = 0;
		int deep = 0;
		for (int x = -4000; x < 4000; x += 5) {
			for (int z = -4000; z < 4000; z += 40) {
				RiverMap.Water water = land.water(x, z);
				if (water != null && water.edge < -0.5 * water.half && water.half < 1.5 && water.level > Land.SEA) {
					streams++;
					deep += land.dry(x, z).height - water.level > 6.0 ? 1 : 0;
				}
			}
		}

		org.junit.jupiter.api.Assertions.assertTrue(streams > 100 && deep < 0.12 * streams, deep + " of " + streams + " are deep");
	}
}
