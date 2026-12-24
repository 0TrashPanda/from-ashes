package dev.trashpanda.fromashes.tally;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CarvingTest {
	/** Holding use repeats every four ticks. */
	private static final int REPEAT = 4;

	private static int notches(final long from, final int strokes) {
		Carving carving = Carving.NONE;
		int notches = 0;
		for (int i = 0; i < strokes; i++) {
			carving = carving.stroke(from + (long) i * REPEAT);
			notches += carving.cutsNotch() ? 1 : 0;
		}

		return notches;
	}

	@Test
	void aNotchTakesItsTime() {
		assertEquals(0, notches(0L, Carving.STROKES - 1));
		assertEquals(1, notches(0L, Carving.STROKES));
	}

	@Test
	void holdingOnCutsOnlyOne() {
		assertEquals(1, notches(1_000L, 500));
	}

	@Test
	void lettingGoStartsOver() {
		Carving almost = new Carving(Carving.STROKES - 1, 100L);
		assertTrue(almost.stroke(100L + Carving.PAUSE).cutsNotch());
		assertTrue(almost.stroke(101L + Carving.PAUSE).begins());
	}

	@Test
	void strokesCannotBeRushed() {
		Carving carving = Carving.NONE.stroke(100L);
		assertSame(carving, carving.stroke(100L));
		assertSame(carving, carving.stroke(102L));
	}
}
