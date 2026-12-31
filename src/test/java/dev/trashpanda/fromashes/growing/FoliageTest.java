package dev.trashpanda.fromashes.growing;

import dev.trashpanda.fromashes.climate.Season;
import dev.trashpanda.fromashes.climate.SeasonTime;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FoliageTest {
	private static final float START = 10.0F;
	private static final float SOUTH = 25.0F;

	private static Foliage at(final Season season, final float progress, final float yearAverage, final float when) {
		return Foliage.at(new SeasonTime(season, progress, 1, 1), yearAverage, when);
	}

	@Test
	void everyTreeIsGreenInSummerAndBareInMidwinter() {
		for (float when = 0.0F; when <= 1.0F; when += 0.1F) {
			assertEquals(new Foliage(0.0F, false), at(Season.SUMMER, 0.5F, START, when));
			assertTrue(at(Season.WINTER, 0.5F, START, when).bare());
			assertEquals(new Foliage(0.0F, false), at(Season.SPRING, 0.2F, START, when));
		}
	}

	@Test
	void everyTreeShowsItsColoursBeforeTheLeavesFall() {
		for (float when = 0.0F; when <= 1.0F; when += 0.1F) {
			boolean full = false;
			boolean bare = false;
			for (float progress = 0.0F; progress < 1.0F; progress += 0.02F) {
				Foliage foliage = at(Season.AUTUMN, progress, START, when);
				assertFalse(bare && !foliage.bare(), "leaves do not come back in autumn");
				full |= foliage.turned() == 1.0F && !foliage.bare();
				bare |= foliage.bare();
			}

			assertTrue(full && bare, "tree " + when);
		}
	}

	@Test
	void theSouthStaysGreen() {
		for (Season season : Season.values()) {
			assertEquals(new Foliage(0.0F, false), at(season, 0.7F, SOUTH, 0.5F));
		}
	}

	@Test
	void whereWintersAreMildLeavesTurnButStay() {
		assertEquals(new Foliage(1.0F, false), at(Season.WINTER, 0.5F, 17.0F, 0.5F));
	}

	@Test
	void cropsGrowFromWarmSpringDaysToMidAutumn() {
		assertEquals(0.0F, GrowthMath.speed(4.0F));
		assertEquals(0.5F, GrowthMath.speed(9.0F), 0.01F);
		assertEquals(1.0F, GrowthMath.speed(25.0F));
	}

	/** Barley starts before wheat, and millet needs a real summer. In the hot south it is the other way round. */
	@Test
	void everyCropHasItsClimate() {
		for (float cool : new float[]{3.0F, 5.0F, 8.0F, 11.0F}) {
			assertTrue(GrowthMath.speedOfHardy(cool) > GrowthMath.speed(cool) && GrowthMath.speedOfHeatLoving(cool) == 0.0F, cool + " degrees");
		}

		assertEquals(1.0F, GrowthMath.speedOfHardy(15.0F));
		assertEquals(0.5F, GrowthMath.speedOfHeatLoving(16.0F), 0.01F);
		assertEquals(0.0F, GrowthMath.speedOfHardy(32.0F));
		assertEquals(1.0F, GrowthMath.speedOfHeatLoving(32.0F));
	}

	/** They go one after the other at the end of autumn, and are all back after the first days of spring. */
	@Test
	void flowersWitherInTheColdOnly() {
		int withered = 0;
		for (float tender = 0.0F; tender <= 1.0F; tender += 0.1F) {
			assertEquals(Flowers.Bloom.WITHERED, Flowers.at(START - 12.0F, false, tender), "blooms in midwinter");
			assertEquals(Flowers.Bloom.FULL, Flowers.at(START, true, tender), "withers too early");
			assertEquals(Flowers.Bloom.FULL, Flowers.at(START, false, tender), "withers in mid spring");
			withered += Flowers.at(5.0F, true, tender) == Flowers.Bloom.WITHERED ? 1 : 0;
		}

		assertTrue(withered > 2 && withered < 9, withered + " of 11 on the same day");
	}

	@Test
	void missedTimeIsLimited() {
		assertEquals(17, GrowthMath.missedTicks(24_000L, 3, 400));
		assertEquals(400, GrowthMath.missedTicks(10_000_000_000L, 3, 400));
		assertEquals(0, GrowthMath.missedTicks(24_000L, 0, 400));
	}
}
