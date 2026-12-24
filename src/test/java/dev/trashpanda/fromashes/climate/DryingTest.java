package dev.trashpanda.fromashes.climate;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DryingTest {
	/** What a hide needs. */
	private static final float DRY = 9_600.0F;

	@Test
	void rainStopsItEvenByTheFire() {
		assertEquals(0.0F, Drying.speed(25.0F, true, true));
	}

	@Test
	void warmthAndFireHelp() {
		assertTrue(Drying.speed(25.0F, false, false) > Drying.speed(5.0F, false, false));
		assertTrue(Drying.speed(5.0F, false, true) > 2.0F * Drying.speed(5.0F, false, false));
	}

	@Test
	void evenInFrostItIsDryWithinTwoDays() {
		assertTrue(DRY / Drying.speed(-20.0F, false, false) <= 48_000.0F);
	}

	@Test
	void byTheFireItTakesLessThanHalfADayInWinter() {
		assertTrue(DRY / Drying.speed(-5.0F, false, true) < 12_000.0F);
	}
}
