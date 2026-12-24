package dev.trashpanda.fromashes.thirst;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ThirstMathTest {
	private static final float DAY = 1_200.0F;

	@Test
	void aRestingBodyLastsLongerThanADay() {
		float loss = ThirstMath.loss(DAY, 0.0F, false, false);
		assertTrue(loss > 14 && loss < ThirstMath.FULL, "a day costs " + loss);
	}

	@Test
	void heatAndRunningDryYouOutAndColdDoesNot() {
		assertTrue(ThirstMath.loss(DAY, 0.8F, false, false) > 2 * ThirstMath.loss(DAY, 0.0F, false, false));
		assertTrue(ThirstMath.loss(DAY, 0.0F, true, false) > ThirstMath.loss(DAY, 0.0F, false, false));
		assertTrue(ThirstMath.loss(DAY, -1.0F, false, false) == ThirstMath.loss(DAY, 0.0F, false, false));
	}

	@Test
	void nobodyDiesOfThirstInBed() {
		assertTrue(ThirstMath.loss(DAY / 2, 0.0F, false, true) < ThirstMath.WEAK);
	}
}
