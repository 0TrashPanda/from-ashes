package dev.trashpanda.fromashes.knapping;

import dev.trashpanda.fromashes.knapping.KnappedShape.Made;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.function.IntPredicate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KnappedShapeTest {
	private static final int SHARDS = 50;

	/** Works along the edge from top to bottom, wherever no flake came off yet. */
	private static KnappedShape along(final KnappedShape raw, final boolean left, final IntPredicate rows, final double size) {
		KnappedShape shape = raw;
		for (int y = 0; y < KnappedShape.HEIGHT; y++) {
			for (int i = 0; i < KnappedShape.WIDTH / 2; i++) {
				int x = left ? i : KnappedShape.WIDTH - 1 - i;
				if (rows.test(y) && shape.isEdge(x, y) && shape.shade(x, y) < 0) {
					shape = shape.strike(x, y, size, false, y).shape();
				}
			}
		}

		return shape;
	}

	@Test
	void oneSideIsAKnifeAndAllOfItASpear() {
		for (int seed = 0; seed < SHARDS; seed++) {
			KnappedShape shape = KnappedShape.raw(seed * 1_237L);
			assertEquals(Made.NOTHING, shape.made());
			assertTrue(shape.isUntouched());
			shape = along(shape, false, y -> !KnappedShape.isTip(y), 5.0);
			assertEquals(Made.KNIFE_BLADE, shape.made(), "one side, seed " + seed);
			shape = along(shape, true, y -> !KnappedShape.isTip(y), 5.0);
			assertEquals(Made.KNIFE_BLADE, shape.made(), "no tip yet, seed " + seed);
			shape = along(along(shape, true, KnappedShape::isTip, 3.0), false, KnappedShape::isTip, 3.0);
			assertEquals(Made.SPEAR_HEAD, shape.made(), "seed " + seed);
		}
	}

	@Test
	void aBladeCanBeTakenUpAgain() {
		for (int seed = 0; seed < SHARDS; seed++) {
			assertEquals(Made.KNIFE_BLADE, KnappedShape.blade(seed * 1_237L).made(), "seed " + seed);
		}
	}

	@Test
	void cutThroughItBreaksInTwo() {
		KnappedShape shape = KnappedShape.raw(5);
		KnappedShape other = null;
		for (int blow = 0; blow < 40 && other == null; blow++) {
			int x = blow % 2 == 0 ? 0 : KnappedShape.WIDTH - 1;
			while (!shape.has(x, 20)) {
				x += blow % 2 == 0 ? 1 : -1;
			}

			KnappedShape.Struck struck = shape.strike(x, 20, 5.0, true, blow);
			shape = struck.shape();
			other = struck.other();
		}

		assertNotNull(other, "it never broke");
		assertTrue(other.made() != Made.CRUMBS && shape.made() != Made.CRUMBS);
	}

	/** Whatever anybody does, it ends in something small and never in an error. */
	@Test
	void wildBlowsWearItAway() {
		Random random = new Random(3);
		for (int seed = 0; seed < SHARDS; seed++) {
			KnappedShape shape = KnappedShape.raw(seed);
			boolean small = false;
			for (int i = 0; i < 200_000 && shape.made() != Made.CRUMBS; i++) {
				int x = random.nextInt(KnappedShape.WIDTH);
				int y = random.nextInt(KnappedShape.HEIGHT);
				if (shape.isEdge(x, y)) {
					shape = shape.strike(x, y, 3.0 + 3.0 * random.nextDouble(), random.nextInt(8) == 0, i).shape();
					small |= shape.made() == Made.ARROW_TIP;
				}
			}

			assertEquals(Made.CRUMBS, shape.made());
			assertTrue(small, "it was never an arrow tip, seed " + seed);
		}
	}
}
