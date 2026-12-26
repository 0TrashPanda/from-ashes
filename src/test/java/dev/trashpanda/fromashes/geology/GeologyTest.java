package dev.trashpanda.fromashes.geology;

import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The geology is random, so these check its character over several worlds rather than single blocks. */
class GeologyTest {
	private static final long[] SEEDS = {1L, 42L, -7L, 123_456_789L, Long.MIN_VALUE + 3, 99L};
	private static final int RANGE = 8_000;

	@Test
	void theSameSeedGivesTheSameGround() {
		Geology first = new Geology(5);
		Geology second = new Geology(5);
		for (int i = -500; i < 500; i++) {
			assertEquals(first.column(i * 13, i * 7).rock(i % 60), second.column(i * 13, i * 7).rock(i % 60));
		}
	}

	@Test
	void everyWorldHasAllRocksAndMineralsWithinReach() {
		for (long seed : SEEDS) {
			Geology geology = new Geology(seed);
			Map<Rock, Integer> rocks = new EnumMap<>(Rock.class);
			Map<Mineral, Integer> minerals = new EnumMap<>(Mineral.class);
			int total = 0;
			for (int x = -RANGE; x < RANGE; x += 53) {
				for (int z = -RANGE; z < RANGE; z += 53) {
					Geology.Column column = geology.column(x, z);
					for (int y = 10; y < 90; y += 16) {
						Rock rock = column.rock(y);
						total++;
						rocks.merge(rock, 1, Integer::sum);
						Mineral mineral = column.visibleMineral(rock, y);
						if (mineral != null) {
							minerals.merge(mineral, 1, Integer::sum);
						}
					}
				}
			}

			System.out.printf("seed %d rocks %s minerals %s of %d%n", seed, rocks, minerals, total);
			for (Rock rock : Rock.values()) {
				assertTrue(rocks.getOrDefault(rock, 0) > total * 0.05, rock + " is too rare in world " + seed);
			}

			for (Mineral mineral : Mineral.WITH_BODIES) {
				double share = minerals.getOrDefault(mineral, 0) / (double) total;
				assertTrue(share > 0.005 && share < 0.15, mineral + " makes up " + share + " of world " + seed);
			}
		}
	}

	@Test
	void mineralsOnlyOccurInTheirHostRock() {
		Geology geology = new Geology(11);
		for (int x = 0; x < 4_000; x += 17) {
			Geology.Column column = geology.column(x, x / 3);
			for (int y = -60; y < 120; y += 5) {
				Rock rock = column.rock(y);
				for (Mineral mineral : Mineral.WITH_BODIES) {
					float concentration = column.concentration(mineral, y);
					assertTrue(concentration >= 0 && concentration <= 1);
					assertTrue(rock == mineral.host() || concentration == 0);
				}

				Mineral visible = column.visibleMineral(rock, y);
				assertTrue(visible == null || column.concentration(visible, y) >= Geology.VISIBLE);
			}
		}
	}

	/** The blocks of a world hold about as much as the concentrations say, and every kind of rock has a place in it. */
	@Test
	void bodiesHoldWhatTheirConcentrationsSay() {
		// What the geology of a world with seed 42 starts from.
		Geology geology = new Geology(8_919_086_391_000_981_166L);
		Map<Mineral, Double> meant = new EnumMap<>(Mineral.class);
		Map<Mineral, Double> bodies = new EnumMap<>(Mineral.class);
		Map<Mineral, Double> traces = new EnumMap<>(Mineral.class);
		Map<RockVariety, Integer> varieties = new EnumMap<>(RockVariety.class);
		int total = 0;
		for (int x = -RANGE; x < RANGE; x += 61) {
			for (int z = -RANGE; z < RANGE; z += 61) {
				Geology.Column column = geology.column(x, z);
				for (int y = -60; y <= 80; y += 5) {
					RockVariety variety = column.variety(y);
					total++;
					varieties.merge(variety, 1, Integer::sum);
					Map<Mineral, Double> held = variety.isMixed() || variety == RockVariety.GNEISS || variety == RockVariety.plain(variety.rock()) ? traces : bodies;
					for (Mineral mineral : Mineral.values()) {
						meant.merge(mineral, (double) column.concentration(mineral, y), Double::sum);
						held.merge(mineral, variety.percent(mineral) / 100.0, Double::sum);
					}
				}
			}
		}

		for (RockVariety variety : RockVariety.values()) {
			double share = 100.0 * varieties.getOrDefault(variety, 0) / total;
			System.out.printf("%s: %.2f%% of the ground%n", variety, share);
			// Crumbly rock is only under soil, which this does not know about.
			assertTrue(variety.isCrumbly() || share > 0.2, variety + " is too rare");
		}

		for (Mineral mineral : Mineral.values()) {
			System.out.printf("%s: before %.3f%%, now %.3f%% in bodies and %.3f%% as traces%n", mineral,
				100.0 * meant.get(mineral) / total, 100.0 * bodies.get(mineral) / total, 100.0 * traces.get(mineral) / total);
		}

		for (Mineral mineral : new Mineral[]{Mineral.FLINT, Mineral.HEMATITE, Mineral.PYRITE}) {
			assertEquals(1.0, bodies.get(mineral) / meant.get(mineral), 0.1, mineral + " changed");
		}

		// Weathering only changes which kind of copper it is.
		assertEquals(1.0, (bodies.get(Mineral.NATIVE_COPPER) + bodies.get(Mineral.MALACHITE)) / (meant.get(Mineral.NATIVE_COPPER) + meant.get(Mineral.MALACHITE)), 0.1);
	}

	/** Borders are uneven and have rock in between, but the bodies and beds stay where they are and as large as they are. */
	@Test
	void bordersOnlyMoveALittle() {
		for (long seed : SEEDS) {
			Geology geology = new Geology(seed);
			Map<Rock, Double> drawn = new EnumMap<>(Rock.class);
			Map<Rock, Double> real = new EnumMap<>(Rock.class);
			int direct = 0;
			int changes = 0;
			int lost = 0;
			for (int x = -RANGE; x < RANGE; x += 83) {
				for (int z = -RANGE; z < RANGE; z += 83) {
					Geology.Column column = geology.column(x, z);
					RockVariety above = null;
					for (int y = 90; y >= -60; y--) {
						RockVariety variety = column.variety(y);
						drawn.merge(column.rock(y), 1.0, Double::sum);
						double all = variety.rocks().values().stream().mapToInt(Integer::intValue).sum();
						variety.rocks().forEach((rock, share) -> real.merge(rock, share / all, Double::sum));
						if (above != null && above != variety && above.rock() != variety.rock()) {
							changes++;
							direct += above.isMixed() || variety.isMixed() ? 0 : 1;
						}

						if (!variety.isMixed() && variety.rock() != column.rock(y) && !isNear(geology, x, y, z, variety.rock())) {
							lost++;
						}

						above = variety;
					}
				}
			}

			System.out.printf("seed %d: rocks as drawn %s, as they are %s, %d of %d changes without rock in between, %d blocks far from their rock%n",
				seed, drawn, real, direct, changes, lost);
			for (Rock rock : Rock.values()) {
				assertEquals(1.0, real.get(rock) / drawn.get(rock), 0.06, rock + " in world " + seed);
			}

			assertTrue(direct < changes * 0.2);
			// Where a border hardly has a direction, a little can end up further away.
			assertTrue(lost < changes * 0.02);
		}
	}

	private static boolean isNear(final Geology geology, final int x, final int y, final int z, final Rock rock) {
		for (int reach = 1; reach <= 10; reach++) {
			for (int[] way : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 1, 0}, {0, -1, 0}, {0, 0, 1}, {0, 0, -1}, {1, 0, 1}, {1, 0, -1}, {-1, 0, 1}, {-1, 0, -1}}) {
				if (geology.column(x + reach * way[0], z + reach * way[2]).rock(y + reach * way[1]) == rock) {
					return true;
				}
			}
		}

		return false;
	}

	/** Minerals should make a quarry, not a vein: walk straight on and measure how long you stay in the same body. */
	@Test
	void mineralsFormLargeBodiesThatGetRicherInwards() {
		for (Mineral mineral : Mineral.WITH_BODIES) {
			int bodies = 0;
			int longest = 0;
			long blocks = 0;
			float richest = 0;
			for (long seed : SEEDS) {
				Geology geology = new Geology(seed);
				for (int z = -RANGE; z < RANGE; z += 97) {
					int start = Integer.MIN_VALUE;
					for (int x = -RANGE; x < RANGE; x += 4) {
						Geology.Column column = geology.column(x, z);
						int y = mineral == Mineral.NATIVE_COPPER ? 20 : 66;
						boolean inside = column.field(mineral) > 0.1F && column.concentration(mineral, y) > Geology.VISIBLE;
						richest = Math.max(richest, column.concentration(mineral, y));
						if (inside && start == Integer.MIN_VALUE) {
							start = x;
						} else if (!inside && start != Integer.MIN_VALUE) {
							bodies++;
							blocks += x - start;
							longest = Math.max(longest, x - start);
							start = Integer.MIN_VALUE;
						}
					}
				}
			}

			System.out.printf("%s: bodies cut %d times, %d blocks across on average, %d at most, richest %.2f%n", mineral, bodies, blocks / bodies, longest, richest);
			assertTrue(blocks / bodies >= 40, mineral + " comes in pieces that are too small");
			assertTrue(longest >= 150);
			assertTrue(richest > 0.55F);
		}
	}

	@Test
	void stainedSoilMeansThereIsOreBelow() {
		Geology geology = new Geology(3);
		int stains = 0;
		int withOre = 0;
		for (int x = -RANGE; x < RANGE; x += 29) {
			for (int z = -RANGE; z < RANGE; z += 67) {
				Geology.Column column = geology.column(x, z);
				Mineral stain = column.stain(70);
				if (stain == null) {
					continue;
				}

				stains++;
				for (int y = 70; y > 10; y--) {
					if (column.visibleMineral(column.rock(y), y) == stain) {
						withOre++;
						break;
					}
				}
			}
		}

		System.out.printf("%d stained columns, %d with ore within 60 blocks%n", stains, withOre);
		assertTrue(stains > 50);
		assertTrue(withOre > stains * 0.5 && withOre < stains, "a sign should be useful but not certain");
	}
}
