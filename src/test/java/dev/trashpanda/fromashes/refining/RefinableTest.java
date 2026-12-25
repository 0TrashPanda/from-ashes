package dev.trashpanda.fromashes.refining;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Comparator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RefinableTest {
	private static Method best(final Refinable mineral) {
		return Arrays.stream(Method.values()).max(Comparator.comparingInt(mineral::yield)).orElseThrow();
	}

	@Test
	void theBestMethodDependsOnTheMineral() {
		assertEquals(Method.HAND, best(Refinable.NATIVE_COPPER));
		assertEquals(Method.HAND, best(Refinable.MALACHITE));
		assertEquals(Method.SLUICE, best(Refinable.HEMATITE));
		assertEquals(Method.SLUICE, best(Refinable.PYRITE));
	}

	@Test
	void everythingLosesALittleAndNothingEverything() {
		for (Refinable mineral : Refinable.values()) {
			// Mica has no use yet, so it stays in the dust.
			assertEquals(mineral != Refinable.MICA, mineral.comesOut(), mineral + "");
			for (Method method : Method.values()) {
				assertTrue(!mineral.comesOut() || mineral.yield(method) >= 20 && mineral.yield(method) < 100, mineral + " " + method);
			}
		}
	}
}
