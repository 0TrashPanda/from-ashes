package dev.trashpanda.fromashes.hides;

import org.junit.jupiter.api.Test;

import java.util.Arrays;

import static dev.trashpanda.fromashes.hides.HideStage.BARE;
import static dev.trashpanda.fromashes.hides.HideStage.DRYING_BARE;
import static dev.trashpanda.fromashes.hides.HideStage.DRYING_FUR;
import static dev.trashpanda.fromashes.hides.HideStage.FLESHED;
import static dev.trashpanda.fromashes.hides.HideStage.LOOSENED;
import static dev.trashpanda.fromashes.hides.HideStage.RAW;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class QuartersTest {
	private static HideStage[] hide(final HideStage... quarters) {
		return quarters;
	}

	@Test
	void workStartsWhereYouPointAndReachesEveryQuarter() {
		for (int at = 0; at < Quarters.COUNT; at++) {
			HideStage[] hide = hide(RAW, RAW, RAW, RAW);
			assertEquals(at, Quarters.next(hide, at, stage -> stage == RAW));
			for (int done = 0; done < Quarters.COUNT; done++) {
				hide[Quarters.next(hide, at, stage -> stage == RAW)] = FLESHED;
			}

			assertTrue(Quarters.all(hide, stage -> stage == FLESHED), Arrays.toString(hide));
			assertEquals(-1, Quarters.next(hide, at, stage -> stage == RAW));
		}
	}

	@Test
	void aLargeHideIsAsMuchWorkAsThreeSmallOnes() {
		assertEquals(3 * HideStage.STROKES, 4 * Quarters.strokes(RAW));
		assertEquals(3 * HideStage.STROKES, 4 * Quarters.strokes(FLESHED));
		assertEquals(3 * HideStage.LOOSE_STROKES, 4 * Quarters.strokes(LOOSENED));
	}

	/** One handful a quarter, and the last gets the rest. */
	@Test
	void threeHandfulsAreEnough() {
		int handfuls = 0;
		for (int untouched = Quarters.COUNT; untouched > 0; handfuls++) {
			untouched--;
			if (Quarters.spreadsOverTheRest(untouched)) {
				untouched = 0;
			}
		}

		assertEquals(3, handfuls);
	}

	@Test
	void itSaysWhatToDoNext() {
		assertEquals("raw", Quarters.whatNext(hide(FLESHED, RAW, FLESHED, FLESHED)));
		assertEquals("fleshed", Quarters.whatNext(hide(FLESHED, FLESHED, FLESHED, FLESHED)));
		assertEquals("half_bare", Quarters.whatNext(hide(FLESHED, BARE, LOOSENED, BARE)));
		assertEquals("loose_already", Quarters.whatNext(hide(LOOSENED, BARE, LOOSENED, BARE)));
		assertEquals("rub_on", Quarters.whatNext(hide(DRYING_FUR, FLESHED, FLESHED, FLESHED)));
		assertEquals("rub_on", Quarters.whatNext(hide(BARE, DRYING_BARE, BARE, BARE)));
		assertEquals("bare", Quarters.whatNext(hide(BARE, BARE, BARE, BARE)));
	}

	@Test
	void looseHairOnlyComesOff() {
		assertEquals(BARE, LOOSENED.scraped());
		assertNull(LOOSENED.greased());
	}
}
