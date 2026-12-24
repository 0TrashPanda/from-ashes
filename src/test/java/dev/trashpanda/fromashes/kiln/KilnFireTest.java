package dev.trashpanda.fromashes.kiln;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KilnFireTest {
	private static KilnFire fill(final boolean charcoal) {
		KilnFire fire = KilnFire.OUT;
		while (fire.hasRoom()) {
			fire = fire.fed(charcoal);
		}

		return fire;
	}

	private static float hottest(final boolean charcoal, final boolean blown) {
		KilnFire fire = fill(charcoal);
		float most = 0.0F;
		while (fire.fuel() > 0) {
			fire = blown ? fire.blown().blown().after(true) : fire.after(true);
			most = Math.max(most, fire.heat());
		}

		return most;
	}

	@Test
	void onlyCharcoalWithAirMeltsCopper() {
		assertTrue(hottest(false, false) > KilnFire.CLAY_HARDENS);
		assertTrue(hottest(false, true) < KilnFire.COPPER_MELTS);
		assertTrue(hottest(true, false) < KilnFire.COPPER_MELTS);
		assertTrue(hottest(true, true) > KilnFire.COPPER_MELTS);
	}

	/** Four pots, or four ingots, on less than a full load. */
	@Test
	void oneLoadIsEnoughForABatch() {
		KilnFire clay = fill(false);
		int hot = 0;
		while (clay.fuel() > 0) {
			clay = clay.after(true);
			hot += clay.heat() >= KilnFire.CLAY_HARDENS ? KilnFire.STEP : 0;
		}

		assertTrue(hot >= 3_000, "hot for " + hot);
		KilnFire copper = fill(true);
		int seconds = 0;
		int molten = 0;
		while (molten < 800) {
			// Only blows when it is worth it.
			copper = copper.heat() > 950.0F ? copper.blown().blown().after(true) : copper.after(true);
			molten += copper.heat() >= KilnFire.COPPER_MELTS ? KilnFire.STEP : 0;
			seconds++;
		}

		assertTrue(copper.fuel() > 0 && seconds < 300, "took " + seconds + " seconds, " + copper.fuel() + " left");
	}

	@Test
	void itCoolsSlowlyAndCharcoalBurnsFirst() {
		KilnFire fire = new KilnFire(900.0F, 100, 100, 0.0F).after(true);
		assertEquals(100, fire.wood());
		assertEquals(80, fire.charcoal());
		assertTrue(new KilnFire(900.0F, 0, 0, 0.0F).after(false).heat() > 890.0F);
		assertEquals(100, new KilnFire(900.0F, 100, 0, 0.0F).after(false).fuel());
	}
}
