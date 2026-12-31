package dev.trashpanda.fromashes.youngtrees;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LabourTest {
	private static final int TALL = 4;

	private static double seconds(final int height, final int strength) {
		return Labour.strokes(height, strength) * Labour.TICKS_PER_STROKE / 20.0;
	}

	@Test
	void aTallOneIsAMinuteWithAShardAndTwentySecondsWithAnAxe() {
		assertEquals(60.0, seconds(TALL, Labour.EDGE), 8.0);
		assertEquals(18.0, seconds(TALL, Labour.AXE), 4.0);
	}

	@Test
	void aSmallOneIsLess() {
		for (int height = 1; height < TALL; height++) {
			assertTrue(seconds(height, Labour.EDGE) < 0.8 * seconds(height + 1, Labour.EDGE), "height " + height);
			assertTrue(seconds(height, Labour.AXE) < seconds(height + 1, Labour.AXE), "height " + height);
		}
	}
}
