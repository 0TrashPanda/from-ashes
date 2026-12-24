package dev.trashpanda.fromashes.cooking;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StewMathTest {
	@Test
	void aStewFeedsBetterThanTheSameMeatRoasted() {
		// Four steaks and four potatoes in four bowls.
		int bowl = StewMath.nutrition(List.of(8, 8, 8, 8, 5, 5, 5, 5), 4);
		assertTrue(4 * bowl > 52, () -> "bowl of " + bowl);
	}

	@Test
	void nothingIsWastedInAFullPot() {
		assertTrue(StewMath.nutrition(List.of(8, 8), 1) > 16);
	}

	@Test
	void moreWaterMakesItThin() {
		assertTrue(StewMath.nutrition(List.of(8, 8), 4) < StewMath.nutrition(List.of(8, 8), 2));
	}

	@Test
	void evenOneMushroomIsWorthSomething() {
		assertEquals(1, StewMath.nutrition(List.of(2), 4));
	}
}
