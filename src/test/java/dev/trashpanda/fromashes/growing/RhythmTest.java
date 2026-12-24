package dev.trashpanda.fromashes.growing;

import org.junit.jupiter.api.Test;

import static dev.trashpanda.fromashes.growing.Rhythm.from;
import static org.junit.jupiter.api.Assertions.assertEquals;

class RhythmTest {
	private static final float MILD = 10.0F;
	private static final Rhythm ROSE = Rhythm.of(from(0.5, Stage.GREEN), from(2.0, Stage.RIPE), from(3.5, Stage.RESTING)).between(4.0F, 20.0F);

	@Test
	void theDateDecides() {
		assertEquals(Stage.RESTING, ROSE.at(0.0F, MILD), "the last phase goes on into the new year");
		assertEquals(Stage.GREEN, ROSE.at(0.5F, MILD));
		assertEquals(Stage.RIPE, ROSE.at(3.4F, MILD));
		assertEquals(Stage.RESTING, ROSE.at(3.9F, MILD));
	}

	@Test
	void itBearsOnlyWhereTheClimateSuitsIt() {
		assertEquals(Stage.RESTING, ROSE.at(2.5F, 3.0F));
		assertEquals(Stage.RESTING, ROSE.at(2.5F, 21.0F));
	}

	@Test
	void whatIsPickedStaysGoneUntilTheHarvestIsOver() {
		assertEquals(Stage.PICKED, ROSE.after(Stage.PICKED, 3.0F, MILD));
		assertEquals(Stage.RESTING, ROSE.after(Stage.PICKED, 3.6F, MILD));
		assertEquals(Stage.RIPE, ROSE.after(Stage.RESTING, 2.0F, MILD));
	}
}
