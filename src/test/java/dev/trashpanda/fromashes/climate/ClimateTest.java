package dev.trashpanda.fromashes.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ClimateTest {
	private static final int DAY = SeasonTime.TICKS_PER_DAY;

	@Test
	void theDefaultYearIsFourSeasonsOfTwelveDays() {
		assertEquals(new SeasonTime(Season.SPRING, 0.0F, 1, 1), SeasonTime.at(0, 12, Season.SPRING));
		assertEquals(12, SeasonTime.at(12L * DAY - 1, 12, Season.SPRING).day());
		assertEquals(Season.SUMMER, SeasonTime.at(12L * DAY, 12, Season.SPRING).season());
		assertEquals(Season.WINTER, SeasonTime.at(36L * DAY, 12, Season.SPRING).season());
		assertEquals(new SeasonTime(Season.SPRING, 0.0F, 1, 2), SeasonTime.at(48L * DAY, 12, Season.SPRING));
	}

	@Test
	void theYearCanStartInAnotherSeason() {
		assertEquals(new SeasonTime(Season.AUTUMN, 0.0F, 1, 1), SeasonTime.at(0, 5, Season.AUTUMN));
		assertEquals(1, SeasonTime.at(10L * DAY, 5, Season.AUTUMN).year(), "a new year counts from when you started");
		assertEquals(2, SeasonTime.at(20L * DAY, 5, Season.AUTUMN).year());
	}

	@Test
	void theNextSeasonIsAlwaysAhead() {
		long clock = 30L * DAY + 500;
		for (Season first : Season.values()) {
			for (Season season : Season.values()) {
				for (int day : new int[]{1, 7, 12}) {
					long ahead = SeasonTime.until(clock, 12, first, season, day);
					SeasonTime then = SeasonTime.at(clock + ahead, 12, first);
					assertEquals(season, then.season());
					assertEquals(day, then.day());
					assertTrue(ahead > 0 && ahead <= 48L * DAY && ahead % DAY == 0, "within a year, at the same time of day");
				}
			}
		}
	}

	@Test
	void midsummerIsWarmestAndMidwinterColdest() {
		assertEquals(1.0F, SeasonTime.at(18L * DAY, 12, Season.SPRING).warmth(), 1.0E-4F);
		assertEquals(-1.0F, SeasonTime.at(42L * DAY, 12, Season.SPRING).warmth(), 1.0E-4F);
	}

	@Test
	void climateRunsFromColdNorthToHotSouthAndLoops() {
		int distance = 20_000;
		assertEquals(0.0F, ClimateMath.latitude(0, distance), 1.0E-6F);
		assertEquals(-1.0F, ClimateMath.latitude(-distance / 2, distance), 1.0E-6F);
		assertEquals(1.0F, ClimateMath.latitude(distance / 2, distance), 1.0E-6F);
		assertEquals(ClimateMath.latitude(1_234, distance), ClimateMath.latitude(1_234 + 2 * distance, distance), 1.0E-4F);
	}

	@Test
	void landIsNamedAfterTheWholeYearAndNotTheSeason() {
		assertEquals("cold", ClimateMath.land(ClimateMath.yearAverage(-1, 64)));
		assertEquals("mild", ClimateMath.land(ClimateMath.yearAverage(0, 64)));
		assertEquals("hot", ClimateMath.land(ClimateMath.yearAverage(1, 64)));
		assertEquals("cold", ClimateMath.land(ClimateMath.yearAverage(0, 200)), "high mountains are cold as well");
	}

	@Test
	void winterFreezesTheStartButNotTheSouth() {
		long noon = 6_000;
		assertTrue(ClimateMath.temperature(0, -1, 64, noon) < 3);
		assertTrue(ClimateMath.temperature(0, 1, 64, noon) > 20);
		assertTrue(ClimateMath.temperature(-1, 0, 64, noon) < 0);
		assertTrue(ClimateMath.temperature(1, -1, 64, noon) > 20);
		assertTrue(ClimateMath.temperature(0, 0, 200, noon) < ClimateMath.temperature(0, 0, 64, noon));
	}
}
