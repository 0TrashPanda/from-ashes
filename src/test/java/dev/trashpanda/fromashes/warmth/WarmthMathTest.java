package dev.trashpanda.fromashes.warmth;

import dev.trashpanda.fromashes.climate.ClimateMath;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Checks the balance with the climate of the real start: temperate, at sea level. */
class WarmthMathTest {
	private static final long NOON = 8_000;
	private static final long NIGHT = 20_000;
	private static final float EARLY_SPRING = -0.7F;
	private static final float MIDWINTER = -1.0F;
	private static final float NO_CLOTHES = 0.0F;
	private static final float FULL_FURS = 20.0F;
	private static final float CAMPFIRE = 26.0F;

	private static float settles(final float season, final long time, final float shelter, final float heat, final float wetness, final float clothes) {
		return WarmthMath.settlesAt(WarmthMath.feelsLike(ClimateMath.temperature(0, season, 64, time), shelter, heat, wetness, clothes, 0.0F));
	}

	@Test
	void theFirstDayIsChillyButSafe() {
		float day = settles(EARLY_SPRING, NOON, 0, 0, 0, NO_CLOTHES);
		assertTrue(day < -0.2F && day > -0.5F, "day " + day);
	}

	@Test
	void theFirstNightIsSurvivableDryButNotSoaked() {
		assertTrue(settles(EARLY_SPRING, NIGHT, 0, 0, 0, NO_CLOTHES) > -0.8F);
		assertTrue(settles(EARLY_SPRING, NIGHT, 0, 0, 1, NO_CLOTHES) < -0.85F, "wet and cold should be deadly");
		assertTrue(settles(EARLY_SPRING, NIGHT, 1, CAMPFIRE, 0, NO_CLOTHES) == 0, "a fire in a shelter is comfortable");
	}

	@Test
	void winterNeedsFireOrFurs() {
		assertTrue(settles(MIDWINTER, NIGHT, 0, 0, 0, NO_CLOTHES) < -0.75F);
		assertTrue(settles(MIDWINTER, NIGHT, 1, CAMPFIRE, 0, NO_CLOTHES) == 0);
		assertTrue(settles(MIDWINTER, NOON, 0, 0, 0, FULL_FURS) == 0, "furs are enough by day");
		assertTrue(settles(MIDWINTER, NIGHT, 0, 0, 1, FULL_FURS) < -0.5F, "wet furs are not");
	}

	@Test
	void summerIsComfortableAndTheSouthIsNot() {
		assertEquals(0.0F, settles(1, NOON, 0, 0, 0, NO_CLOTHES));
		float south = WarmthMath.feelsLike(ClimateMath.temperature(1, 1, 64, NOON), 0, 0, 0, 0, 0.0F);
		assertTrue(WarmthMath.settlesAt(south) > 0.3F);
		assertTrue(WarmthMath.settlesAt(WarmthMath.feelsLike(ClimateMath.temperature(1, 1, 64, NOON), 0, 0, 1, 0, 0.0F)) < 0.1F, "a swim cools you down");
	}

	@Test
	void windChillsUnlessFursOrHeatStopIt() {
		assertEquals(5.0F, WarmthMath.inWind(5, 0.25F, 0, NO_CLOTHES), "a breeze is nothing");
		float front = WarmthMath.inWind(5, 0.5F, 0, NO_CLOTHES);
		float storm = WarmthMath.inWind(5, 1, 0, NO_CLOTHES);
		assertTrue(storm < front - 2 && front < 4, front + " " + storm);
		assertEquals(5.0F, WarmthMath.inWind(5, 1, 0, FULL_FURS), "furs keep it out");
		assertTrue(WarmthMath.inWind(5, 1, 1, FULL_FURS) < 1, "wet furs do not");
		assertEquals(30.0F, WarmthMath.inWind(30, 1, 0, NO_CLOTHES), "hot wind does not cool");
	}

	@Test
	void fireNeverOverheatsAndWarmsFasterThanColdCools() {
		assertEquals(0.0F, settles(1, NOON, 1, CAMPFIRE, 0, FULL_FURS));
		float cooled = WarmthMath.warmthAfter(0, -1, 60);
		float warmed = WarmthMath.warmthAfter(-1, 0, 60);
		assertTrue(warmed + 1 > -cooled * 2);
	}

	@Test
	void manySmallStepsEqualOneBigOne() {
		float body = 0;
		for (int i = 0; i < 300; i++) {
			body = WarmthMath.warmthAfter(body, -0.9F, 1);
		}

		assertEquals(WarmthMath.warmthAfter(0, -0.9F, 300), body, 0.001F);
	}

	@Test
	void dryingTakesAWhileUnlessThereIsAFire() {
		float alone = WarmthMath.wetnessAfter(1, false, false, 8, 0, 60);
		float byTheFire = WarmthMath.wetnessAfter(1, false, false, 8, CAMPFIRE, 60);
		assertTrue(alone > 0.5F && byTheFire < 0.2F, alone + " " + byTheFire);
	}
}
