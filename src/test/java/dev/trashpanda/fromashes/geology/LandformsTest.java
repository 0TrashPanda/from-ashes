package dev.trashpanda.fromashes.geology;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The land may hint at the rock, but the rock never follows the land. */
class LandformsTest {
	private static final long[] SEEDS = {1L, 42L, -7L, 123_456_789L, Long.MIN_VALUE + 3, 99L};
	private static final int RANGE = 6_000;
	/** Rocks and minerals of world 42, from before the land had anything to do with them. */
	private static final long GROUND_OF_42 = -5425214297930816601L;

	/** Rolling hills between y 66 and 130. */
	private static float hill(final int x, final int z) {
		return 98.0F + 20.0F * (float) Math.sin(x / 97.0 + Math.sin(z / 210.0)) + 12.0F * (float) Math.sin(z / 71.0 + x / 190.0);
	}

	@Test
	void theRockAndMineralsStayWhereTheyWere() {
		Geology geology = new Geology(42);
		long hash = 0;
		for (int x = -4000; x < 4000; x += 151) {
			for (int z = -4000; z < 4000; z += 151) {
				Geology.Column column = geology.column(x, z);
				for (int y = -60; y < 120; y += 12) {
					hash = 31 * hash + column.rock(y).ordinal();
					for (Mineral mineral : Mineral.WITH_BODIES) {
						hash = 31 * hash + Math.round(1000 * column.concentration(mineral, y));
					}
				}
			}
		}

		assertEquals(GROUND_OF_42, hash);
	}

	@Test
	void theSameSeedGivesTheSameLand() {
		Landforms first = new Landforms(new Geology(5));
		Landforms second = new Landforms(new Geology(5));
		for (int i = -500; i < 500; i++) {
			assertEquals(first.shape(i * 13, i * 7, 100.0F), second.shape(i * 13, i * 7, 100.0F));
		}
	}

	@Test
	void lowLandStaysAndHigherLandStaysHigher() {
		for (long seed : SEEDS) {
			Landforms landforms = new Landforms(new Geology(seed));
			float most = 0.0F;
			for (int x = -RANGE; x < RANGE; x += 211) {
				for (int z = -RANGE; z < RANGE; z += 211) {
					float before = Float.NEGATIVE_INFINITY;
					for (float height = 40.0F; height < 200.0F; height += 0.5F) {
						float shaped = landforms.shape(x, z, height);
						assertTrue(shaped >= before - 0.001F, "a pit at " + x + " " + height + " " + z);
						assertTrue(height > Landforms.LOW_LAND || shaped == height, "low land moved");
						most = Math.max(most, Math.abs(shaped - height));
						before = shaped;
					}
				}
			}

			System.out.printf("seed %d: heights move %.1f blocks at most%n", seed, most);
			assertTrue(most > 5.0F && most <= Landforms.MOST);
		}
	}

	/** Tilted beds may end in a scarp, but the land is never torn off at a line. */
	@Test
	void theLandIsNeverTornApart() {
		for (long seed : SEEDS) {
			Landforms landforms = new Landforms(new Geology(seed));
			for (int z = -RANGE; z < RANGE; z += 499) {
				for (int height = 75; height < 130; height += 9) {
					float before = landforms.shape(-RANGE, z, height);
					for (int x = -RANGE + 1; x < RANGE; x++) {
						float shaped = landforms.shape(x, z, height);
						assertTrue(Math.abs(shaped - before) < 8.0F, "a wall of " + (shaped - before) + " at " + x + " " + z);
						before = shaped;
					}
				}
			}
		}
	}

	@Test
	void flatLandLiesOnTheRockThatMadeIt() {
		int[] limestone = new int[3];
		int[] sandstone = new int[3];
		for (long seed : SEEDS) {
			Geology geology = new Geology(seed);
			Landforms landforms = new Landforms(geology);
			for (int x = -RANGE; x < RANGE; x += 41) {
				for (int z = -RANGE; z < RANGE; z += 41) {
					Geology.Column column = geology.column(x, z);
					float height = hill(x, z);
					if (column.region() > Geology.GRANITIC_ABOVE - 0.1F || landforms.strength(x, z) < 1.0F || height < 85.0F) {
						continue;
					}

					float tables = landforms.sandstoneTables(x, z);
					count(limestone, sandstone, 0, column.rock((int) Math.floor(height)));
					if (tables == 0.0F || tables == 1.0F) {
						count(limestone, sandstone, tables == 0.0F ? 1 : 2, column.rock((int) Math.floor(landforms.shape(x, z, height))));
					}
				}
			}
		}

		double before = limestone[0] / (double) (limestone[0] + sandstone[0]);
		double tables = limestone[1] / (double) (limestone[1] + sandstone[1]);
		double mesas = limestone[2] / (double) (limestone[2] + sandstone[2]);
		System.out.printf("limestone at the surface: %.2f, on its own tables %.2f, on mesas %.2f%n", before, tables, mesas);
		assertTrue(tables > 0.75 && mesas < 0.25);
	}

	private static void count(final int[] limestone, final int[] sandstone, final int kind, final Rock rock) {
		if (rock == Rock.LIMESTONE) {
			limestone[kind]++;
		} else if (rock == Rock.SANDSTONE) {
			sandstone[kind]++;
		}
	}

	@Test
	void itIsOnlyAHint() {
		for (long seed : SEEDS) {
			Landforms landforms = new Landforms(new Geology(seed));
			int hills = 0;
			int silent = 0;
			int clear = 0;
			for (int x = -RANGE; x < RANGE; x += 37) {
				for (int z = -RANGE; z < RANGE; z += 37) {
					hills++;
					float strength = landforms.strength(x, z);
					silent += strength < 0.25F ? 1 : 0;
					clear += strength > 0.75F ? 1 : 0;
				}
			}

			System.out.printf("seed %d: %.2f of the land shows next to nothing, %.2f is clear%n", seed, silent / (double) hills, clear / (double) hills);
			assertTrue(silent > hills * 0.15 && silent < hills * 0.45);
			assertTrue(clear > hills * 0.35);
		}
	}

	@Test
	void onlySomeGraniteIsBareAndMoreOfItHigherUp() {
		Geology geology = new Geology(3);
		Landforms landforms = new Landforms(geology);
		int granite = 0;
		int low = 0;
		int high = 0;
		for (int x = -RANGE; x < RANGE; x += 19) {
			for (int z = -RANGE; z < RANGE; z += 23) {
				Geology.Column column = geology.column(x, z);
				if (column.rock(80) != Rock.GRANITE || column.rock(120) != Rock.GRANITE) {
					assertTrue(column.rock(80) == Rock.GRANITE || !landforms.isBare(column, x, 80, z));
					continue;
				}

				granite++;
				low += landforms.isBare(column, x, 80, z) ? 1 : 0;
				high += landforms.isBare(column, x, 120, z) ? 1 : 0;
			}
		}

		System.out.printf("bare granite: %.2f at y 80, %.2f at y 120%n", low / (double) granite, high / (double) granite);
		assertTrue(low > 0 && low < high && high > granite * 0.1 && high < granite * 0.5);
	}
}
