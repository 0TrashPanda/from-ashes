package dev.trashpanda.fromashes.wildlife;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AntlersTest {
	@Test
	void aYearOfAStag() {
		assertEquals(Antlers.NONE, Antlers.at(0.0F, 0.0F));
		assertEquals(Antlers.BUD, Antlers.at(0.1F, 0.0F));
		assertEquals(Antlers.VELVET, Antlers.at(0.3F, 0.0F));
		// All of autumn, when they fight, and most of winter.
		for (float late : new float[] {0.0F, 0.5F, 1.0F}) {
			assertEquals(Antlers.HARD, Antlers.at(0.5F, late));
			assertEquals(Antlers.HARD, Antlers.at(0.9F, late));
			assertEquals(Antlers.NONE, Antlers.at(0.98F, late));
			assertEquals(Antlers.NONE, Antlers.at(0.0F, late));
		}

		assertEquals(Antlers.ONE, Antlers.at(0.925F, 0.0F));
		assertEquals(Antlers.HARD, Antlers.at(0.925F, 1.0F));
	}

	@Test
	void everyAntlerFallsOnce() {
		int fallen = 0;
		Antlers before = Antlers.HARD;
		for (float year = 0.5F; year < 1.4F; year += 0.001F) {
			Antlers now = Antlers.at(year % 1.0F, 0.3F);
			fallen += Antlers.fallen(before, now);
			before = now;
		}

		assertEquals(2, fallen);
		// Nobody was there to see it.
		assertEquals(2, Antlers.fallen(Antlers.HARD, Antlers.VELVET));
		assertEquals(1, Antlers.fallen(Antlers.ONE, Antlers.NONE));
		assertEquals(0, Antlers.fallen(Antlers.VELVET, Antlers.HARD));
	}
}
