package dev.trashpanda.fromashes.food;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class FreshnessTest {
	private static final int MEAT = 2 * Freshness.DAY;

	private static int daysUntilRotten(final float temperature) {
		Freshness food = Freshness.fresh(0);
		int period = 0;
		while (food.stage(MEAT) != Freshness.Stage.ROTTEN) {
			food = food.after(++period, Freshness.rate(temperature));
		}

		return period / 4;
	}

	@Test
	void frostKeepsRawMeatForAWinterAndSummerDoesNot() {
		assertEquals(2, daysUntilRotten(20.0F));
		assertEquals(4, daysUntilRotten(12.0F));
		assertEquals(16, daysUntilRotten(-5.0F));
		assertTrue(daysUntilRotten(32.0F) < 2);
	}

	@Test
	void lookingOftenOrOnceGivesTheSame() {
		Freshness often = Freshness.fresh(10);
		for (int period = 11; period <= 40; period++) {
			often = often.after(period, 0.25F);
		}

		assertEquals(often, Freshness.fresh(10).after(40, 0.25F));
	}

	@Test
	void aClockSetBackDoesNotMakeFoodYounger() {
		Freshness old = new Freshness(9_000, 100);
		assertEquals(9_000, old.after(3, 1.0F).spent());
	}

	@Test
	void whatIsSaidHelpsToPlan() {
		assertEquals("today", Freshness.keeps(Freshness.DAY / 3, 12));
		assertEquals("tomorrow", Freshness.keeps(Freshness.DAY, 12));
		assertEquals("day_or_two", Freshness.keeps(2 * Freshness.DAY, 12));
		assertEquals("days", Freshness.keeps(4 * Freshness.DAY, 12));
		assertEquals("many_days", Freshness.keeps(8 * Freshness.DAY, 12));
		assertEquals("season", Freshness.keeps(16 * Freshness.DAY, 12));
	}

	@Test
	void stagesFollowEachOther() {
		assertEquals(Freshness.Stage.FRESH, new Freshness(0, 0).stage(MEAT));
		assertEquals(Freshness.Stage.OLD, new Freshness(MEAT / 2, 0).stage(MEAT));
		assertEquals(Freshness.Stage.ALMOST_ROTTEN, new Freshness(MEAT * 4 / 5, 0).stage(MEAT));
		assertEquals(Freshness.Stage.ROTTEN, new Freshness(MEAT, 0).stage(MEAT));
	}
}
