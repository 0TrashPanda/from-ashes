package dev.trashpanda.fromashes.fire;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StrokesTest {
	private static final int[] LENGTHS = {40, 70, 120};

	@Test
	void everyStrokeLandsOnceAndTheLastOneAtTheEnd() {
		for (Strokes way : Strokes.values()) {
			for (int ticks : LENGTHS) {
				List<Integer> landed = landings(way, ticks);
				assertEquals(way.count(), landed.size(), way + " in " + ticks);
				assertEquals(ticks, landed.getLast(), way + " in " + ticks);
			}
		}
	}

	@Test
	void theyGetFaster() {
		for (Strokes way : Strokes.values()) {
			List<Integer> landed = landings(way, 120);
			int last = landed.getLast() - landed.get(landed.size() - 2);
			assertTrue(landed.getFirst() > last, way + " begins with " + landed.getFirst() + " ticks and ends with " + last);
		}
	}

	@Test
	void thePalmsSlideDownAndStartAgainAtTheTop() {
		assertEquals(0.0F, Strokes.slide(0.0F), 1.0E-4F);
		assertEquals(1.0F, Strokes.slide(Strokes.SLIDE - 1.0F), 1.0E-4F);
		assertEquals(0.0F, Strokes.slide(Strokes.SLIDE), 1.0E-4F);
		assertEquals(0, Strokes.PALMS.count() % Strokes.SLIDE, "it ends in the middle of a slide");
	}

	@Test
	void theFlintIsDownWhenItHits() {
		assertEquals(0.0F, Strokes.lift(1.0F), 1.0E-4F);
		assertEquals(0.0F, Strokes.lift(1.9999F), 1.0E-2F);
		assertEquals(1.0F, Strokes.lift(1.75F), 1.0E-4F);
	}

	@Test
	void nothingJumps() {
		for (float stroke = 0.0F; stroke < 2 * Strokes.SLIDE; stroke += 0.01F) {
			assertTrue(Math.abs(Strokes.sway(stroke + 0.01F) - Strokes.sway(stroke)) < 0.1F, "the hands at " + stroke);
			assertTrue(Math.abs(Strokes.slide(stroke + 0.01F) - Strokes.slide(stroke)) < 0.1F, "the slide at " + stroke);
			assertTrue(Math.abs(Strokes.lift(stroke + 0.01F) - Strokes.lift(stroke)) < 0.1F, "the flint at " + stroke);
		}
	}

	private static List<Integer> landings(final Strokes way, final int ticks) {
		List<Integer> landed = new ArrayList<>();
		for (int tick = 1; tick <= ticks; tick++) {
			if (way.lands(tick, ticks)) {
				landed.add(tick);
			}
		}

		return landed;
	}
}
