package dev.trashpanda.fromashes.cooking;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PotHeatTest {
	private static final int MINUTE = 1_200;

	@Test
	void aFireBoilsItAndNoMore() {
		assertEquals(100.0F, PotHeat.overFire(PotHeat.COLD, MINUTE));
	}

	@Test
	void aHandCanGoInAfterAMinuteOrTwo() {
		assertTrue(PotHeat.offTheFire(100.0F, 15.0F, MINUTE / 2, false) > PotHeat.SCALDS);
		assertTrue(PotHeat.offTheFire(100.0F, 15.0F, 2 * MINUTE, false) < PotHeat.SCALDS);
	}

	@Test
	void coldAirIsFasterAndEmbersAreSlower() {
		float mild = PotHeat.offTheFire(100.0F, 15.0F, MINUTE, false);
		assertTrue(PotHeat.offTheFire(100.0F, -10.0F, MINUTE, false) < mild);
		assertTrue(PotHeat.offTheFire(100.0F, 28.0F, MINUTE, false) > mild);
		assertTrue(PotHeat.offTheFire(100.0F, 15.0F, MINUTE, true) > mild);
	}

	@Test
	void fatSetsEvenInTheDesert() {
		assertTrue(PotHeat.offTheFire(100.0F, 45.0F, 5 * MINUTE, false) < PotHeat.SETS);
	}

	/** The pot looks once a second near a player and in one long step after a while away. */
	@Test
	void manyStepsAreAsGoodAsOne() {
		float heat = 100.0F;
		for (int i = 0; i < 60; i++) {
			heat = PotHeat.offTheFire(heat, 10.0F, 20, false);
		}

		assertEquals(PotHeat.offTheFire(100.0F, 10.0F, MINUTE, false), heat, 0.01F);
	}

	@Test
	void coldWaterCoolsIt() {
		assertEquals(57.5F, PotHeat.mixed(100.0F, 2, 2));
	}

	@Test
	void moreFatTakesLongerAgain() {
		assertEquals(1_200, Rendering.progressWithOneMore(2_400, 1, Rendering.TAKES, Rendering.TAKES));
		assertEquals(0, Rendering.progressWithOneMore(600, 0, 1_200, Rendering.TAKES));
		// A carrot makes a stew of it, which takes half the time.
		assertEquals(600, Rendering.progressWithOneMore(2_400, 1, Rendering.TAKES, 1_200));
	}

	@Test
	void theLumpsSoftenOnTheWay() {
		assertFalse(Rendering.isSoft(0));
		assertTrue(Rendering.isSoft(Rendering.TAKES / 2));
		assertFalse(Rendering.isMelting(Rendering.TAKES / 2));
		assertTrue(Rendering.isMelting(Rendering.TAKES - 1));
	}

	@Test
	void everyPotLeavesScraps() {
		assertEquals(1, Rendering.scraps(1));
		assertEquals(4, Rendering.scraps(8));
	}
}
