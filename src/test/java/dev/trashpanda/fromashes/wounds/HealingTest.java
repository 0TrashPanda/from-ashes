package dev.trashpanda.fromashes.wounds;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HealingTest {
	private static float rate(final float food, final float water, final float warmth, final int kinds, final boolean resting, final boolean asleep) {
		return Healing.perMinute(food, water, warmth, kinds, resting, asleep, false);
	}

	@Test
	void caringForYourselfPaysOff() {
		float plain = rate(20, 20, 0, 2, false, false);
		assertEquals(Healing.BASE, plain);
		assertTrue(rate(20, 20, 0, 4, false, false) > plain);
		assertTrue(rate(10, 20, 0, 2, false, false) < plain);
		assertTrue(rate(20, 20, -0.4F, 2, false, false) < plain);
		assertTrue(rate(20, 20, 0, 2, true, false) > 2 * plain);
		// A night in bed after a good dinner heals almost everything.
		assertTrue(rate(20, 20, 0, 2, false, true) * 10 >= 20);
	}

	@Test
	void hungerThirstAndFrostStopIt() {
		assertEquals(0.0F, rate(4, 20, 0, 4, true, false));
		assertEquals(0.0F, rate(20, 2, 0, 4, true, false));
		assertEquals(0.0F, rate(20, 20, -0.9F, 4, true, false));
	}

	@Test
	void bigBodiesTakeMore() {
		assertEquals(Injury.DEEP_WOUND, Injury.of(Injury.Kind.SHARP, 4 / 10.0F));
		assertEquals(Injury.CUT, Injury.of(Injury.Kind.SHARP, 4 / 20.0F));
		assertEquals(Injury.SCRATCH, Injury.of(Injury.Kind.SHARP, 4 / 40.0F));
		assertNull(Injury.of(Injury.Kind.SHARP, 1 / 40.0F));
		assertEquals(Injury.FRACTURE, Injury.of(Injury.Kind.BLUNT, 6 / 20.0F));
		assertNull(Injury.of(Injury.Kind.BLUNT, 5 / 20.0F));
	}
}
