package dev.trashpanda.fromashes.animals;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SensesTest {
	@Test
	void stalkingWorks() {
		float walking = Senses.range(14, false, false, false, 1, false, false);
		float sneaking = Senses.range(14, true, false, false, 1, false, false);
		float behind = Senses.range(14, true, false, false, -1, false, false);
		assertTrue(Senses.range(14, false, false, true, 1, false, false) > walking);
		assertTrue(sneaking < walking / 2);
		// Close enough to hit it, if you come from behind.
		assertTrue(behind < 3.0F);
		assertTrue(Senses.range(14, true, false, false, -1, false, true) > walking);
	}

	@Test
	void mistHidesYouButNotAltogether() {
		assertTrue(Senses.inMist(14, 0) == 14);
		assertTrue(Senses.inMist(14, 1) < 7 && Senses.inMist(14, 1) > 3);
	}

	@Test
	void foodBringsThemCloseUnlessYouRun() {
		assertTrue(Senses.range(13, false, false, false, 1, true, false) < 2.5F);
		assertTrue(Senses.range(13, false, false, true, 1, true, false) > 13.0F);
	}
}
