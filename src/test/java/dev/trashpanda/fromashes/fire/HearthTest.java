package dev.trashpanda.fromashes.fire;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HearthTest {
	private static final int LOG = 6_000;
	private static final int NIGHT = 11_000;

	@Test
	void aFewLogsLastANight() {
		Hearth fire = new Hearth(0, 0, 0).fed(LOG).fed(LOG);
		assertTrue(fire.after(NIGHT, 20, true, false).fuel() > 0);
		assertEquals(0, new Hearth(LOG, 0, 0).after(NIGHT, 20, true, false).fuel());
	}

	@Test
	void embersOutliveTheFlames() {
		Hearth justOut = new Hearth(100, 0, 0).after(200, 20, true, false);
		assertEquals(0, justOut.fuel());
		assertEquals(Hearth.EMBERS_GLOW - 100, justOut.embers());
		assertEquals(0, justOut.after(200 + Hearth.EMBERS_GLOW, 20, false, false).embers());
		// Away for days: cold.
		assertEquals(0, new Hearth(100, 0, 0).after(100_000, 20, true, false).embers());
	}

	@Test
	void rainEatsFuelAndKillsEmbers() {
		assertTrue(new Hearth(LOG, 0, 0).after(1_000, 20, true, true).fuel() < new Hearth(LOG, 0, 0).after(1_000, 20, true, false).fuel());
		assertEquals(0, new Hearth(LOG, 500, 0).after(20, 20, false, true).embers());
	}

	@Test
	void fuelLastsWhileUnlitAndAClockSetBackDoesNoHarm() {
		assertEquals(LOG, new Hearth(LOG, 0, 0).after(100_000, 20, false, false).fuel());
		assertEquals(LOG - 20, new Hearth(LOG, 0, 90_000).after(0, 20, true, false).fuel());
	}

	@Test
	void aFullFireCannotBeStuffed() {
		Hearth fire = new Hearth(0, 0, 0);
		int logs = 0;
		while (fire.hasRoomFor(LOG)) {
			fire = fire.fed(LOG);
			logs++;
		}

		assertEquals(4, logs);
		assertEquals(Hearth.MOST_FUEL, fire.fuel());
		assertFalse(fire.hasRoomFor(500));
	}

	@Test
	void failingMakesTheNextTryLikelier() {
		float missed = 1.0F;
		float expected = 0.0F;
		for (int tries = 0; tries < 30; tries++) {
			expected += missed;
			missed *= 1.0F - Hearth.chanceToLight(0.25F, tries);
		}

		System.out.printf("a hand drill takes %.1f tries on average%n", expected);
		assertTrue(expected > 2.0F && expected < 3.5F);
		assertEquals(1.0F, Hearth.chanceToLight(0.25F, 100));
	}
}
