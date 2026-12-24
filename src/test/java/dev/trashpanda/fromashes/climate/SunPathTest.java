package dev.trashpanda.fromashes.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SunPathTest {
	private static final int DAY = SeasonTime.TICKS_PER_DAY;
	/** When vanilla's sun touches the horizon. */
	private static final int SUNSET = 12_782;

	private static float northOnDay(final int day) {
		return SunPath.north(SunPath.tilt(SeasonTime.at((long) day * DAY, 12, Season.SPRING).warmth()));
	}

	private static int daylight(final float warmth) {
		int noon = DAY / 4;
		int ticks = noon;
		while (SunPath.skyTime(ticks, warmth) < SUNSET) {
			ticks++;
		}

		return 2 * (ticks - noon);
	}

	@Test
	void theSunIsLowInWinter() {
		assertEquals(20.0F, SunPath.tilt(1.0F), 1.0E-4F);
		assertEquals(60.0F, SunPath.tilt(-1.0F), 1.0E-4F);
	}

	@Test
	void theShadowGrowsEveryDayOfAutumn() {
		for (int day = 24; day < 36; day++) {
			// Half a pixel for something one block tall. A post is taller.
			assertTrue(northOnDay(day + 1) - northOnDay(day) > 0.5F / 16.0F, "day " + day);
		}
	}

	@Test
	void theShadowPointsAwayFromTheSun() {
		assertTrue(SunPath.east(40.0F, -45.0F) < 0.0F, "the morning sun is in the east");
		assertEquals(0.0F, SunPath.east(40.0F, 0.0F), 1.0E-6F);
		assertTrue(SunPath.east(40.0F, 45.0F) > 0.0F, "the evening sun is in the west");
		assertTrue(SunPath.height(40.0F, 100.0F) < 0.0F, "night");
	}

	@Test
	void noonAndMidnightStayWhereTheyAre() {
		for (float warmth : new float[]{-1.0F, -0.3F, 0.0F, 0.7F, 1.0F}) {
			assertEquals(5L * DAY + 6_000, SunPath.skyTime(5L * DAY + 6_000, warmth));
			assertEquals(5L * DAY + 18_000, SunPath.skyTime(5L * DAY + 18_000, warmth));
		}
	}

	@Test
	void theSkyNeverGoesBack() {
		for (float warmth : new float[]{-1.0F, 1.0F}) {
			for (long tick = 0; tick < 2L * DAY; tick++) {
				assertTrue(SunPath.skyTime(tick + 1, warmth) >= SunPath.skyTime(tick, warmth), "tick " + tick);
			}
		}
	}

	@Test
	void winterDaysAreShort() {
		assertEquals(10_080, daylight(-1.0F), 60);
		assertEquals(13_564, daylight(0.0F), 60);
		assertEquals(16_550, daylight(1.0F), 60);
	}

	@Test
	void sleepersWakeInTheLight() {
		assertEquals(0, SunPath.wakeTime(1.0F));
		assertEquals(0, SunPath.wakeTime(0.0F));
		int winter = SunPath.wakeTime(-1.0F);
		assertEquals(1_640, winter, 20);
		assertEquals(0L, SunPath.skyTime(winter, -1.0F), 2);
	}
}
