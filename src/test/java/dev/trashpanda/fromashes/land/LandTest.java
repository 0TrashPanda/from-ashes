package dev.trashpanda.fromashes.land;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Works out so much land that its tests run side by side. */
@Execution(ExecutionMode.CONCURRENT)
class LandTest {
	private static final long[] SEEDS = {42L, 7L, 1234L};
	private static final int HALF = 8192;
	private static final int STEP = 64;

	private static void everywhere(final Land land, final java.util.function.Consumer<Land.Place> look) {
		for (int x = -HALF; x < HALF; x += STEP) {
			for (int z = -HALF; z < HALF; z += STEP) {
				look.accept(land.at(x, z));
			}
		}
	}

	@Test
	void everythingFitsIntoTheWorld() {
		for (long seed : SEEDS) {
			everywhere(new Land(seed, 1.0, 1.0), place -> assertTrue(place.height > 0.0 && place.height < 490.0, "y " + place.height));
		}
	}

	@Test
	void thereIsMoreLandThanSeaAndSomeOfItIsHigh() {
		for (long seed : SEEDS) {
			int[] counts = new int[4];
			everywhere(new Land(seed, 1.0, 1.0), place -> {
				counts[0]++;
				counts[1] += place.height >= Land.SEA ? 1 : 0;
				counts[2] += place.height > 120.0 ? 1 : 0;
				counts[3] += place.height > 300.0 ? 1 : 0;
			});
			assertEquals(0.67, (double) counts[1] / counts[0], 0.15, "share of land");
			assertEquals(0.18, (double) counts[2] / counts[0], 0.10, "share of high land");
			assertTrue(counts[3] > 0, "no great mountain");
		}
	}

	@Test
	void mostMountainSidesCanBeWalked() {
		for (long seed : SEEDS) {
			Land land = new Land(seed, 1.0, 1.0);
			int high = 0;
			int walkable = 0;
			int cliffs = 0;
			for (int x = -HALF; x < HALF; x += STEP) {
				for (int z = -HALF; z < HALF; z += STEP) {
					double height = land.at(x, z).height;
					if (height > 120.0) {
						double slope = Math.hypot(land.at(x + 8, z).height - height, land.at(x, z + 8).height - height) / 8.0;
						high++;
						walkable += slope < Math.tan(Math.toRadians(35.0)) ? 1 : 0;
						cliffs += slope > Math.tan(Math.toRadians(50.0)) ? 1 : 0;
					}
				}
			}

			assertTrue(walkable > 0.65 * high, walkable + " of " + high + " can be walked");
			assertTrue(cliffs > 0.01 * high && cliffs < 0.12 * high, cliffs + " of " + high + " are cliffs");
		}
	}

	@Test
	void aLargerSizeIsTheSameLandButWider() {
		// Gullies stay in proportion too, so everything but the slope is the same.
		Land.Place normal = new Land(42L, 1.0, 1.0).at(1000, -600);
		Land.Place wide = new Land(42L, 2.0, 1.0).at(2000, -1200);
		assertEquals(normal.inland, wide.inland, 1.0E-9);
		assertEquals(normal.uplift, wide.uplift, 1.0E-9);
	}

	@Test
	void biomesFitTheShape() {
		for (long seed : SEEDS) {
			everywhere(new Land(seed, 1.0, 1.0), place -> {
				assertEquals(place.inland > 0.0, LandClimate.continents(place) > -0.19, "coast at " + place.inland);
				if (place.height > 330.0 && place.river == 0.0) {
					assertTrue(LandClimate.erosion(place) < -0.375, "no mountain biome at " + place.height);
				}

				if (place.height > Land.SEA + 90.0 && place.river == 0.0) {
					assertTrue(Math.abs(LandClimate.ridges(place)) > 0.05, "a river biome without a river");
				}
			});
		}
	}

	@Test
	void worldsStartByARiver() {
		for (long seed = 1; seed <= 20; seed++) {
			Land land = new Land(seed * 7919L, 1.0, 1.0);
			int[] start = LandStart.find(land);
			assertTrue(LandStart.score(land, start[0], start[1]) > 0.0, "no river near " + start[0] + " " + start[1]);
		}
	}

	/** Distant Horizons and the game ask from many threads at once. */
	@Test
	void threadsDoNotDisturbEachOther() {
		Land land = new Land(42L, 1.0, 1.0);
		NearbyLand nearby = NearbyLand.of(42L, 1.0);
		IntStream.range(0, 200_000).parallel().forEach(i -> {
			int x = i % 97 * 4 - 200;
			int z = i / 97 % 89 * 4;
			assertEquals(land.at(x, z).height, nearby.at(x, z).height);
		});
	}
}
