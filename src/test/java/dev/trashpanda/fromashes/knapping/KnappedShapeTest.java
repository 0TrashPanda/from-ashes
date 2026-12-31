package dev.trashpanda.fromashes.knapping;

import dev.trashpanda.fromashes.knapping.KnappedShape.Made;
import net.minecraft.util.RandomSource;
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

	/** Untouched pieces become a plain shard again, so work that does not show would be lost. */
	@Test
	void everyBlowLeavesAMark() {
		RandomSource random = RandomSource.create(5L);
		for (int i = 0; i < 5_000; i++) {
			KnappedShape raw = KnappedShape.raw(random.nextInt(62_800));
			int x = KnappedShape.WIDTH - 1;
			while (!raw.isEdge(x, 20)) {
				x--;
			}

			KnappedShape.Struck struck = Flaker.STICK.strike(raw, x, 20, 0.5F, 0.85F, i % 4 == 0, random);
			assertTrue(!struck.shape().isUntouched(), "no mark after blow " + i);
		}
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

	/** A half is nothing yet, only a small point is an arrow tip. */
	@Test
	void aHalfBecomesAnArrowTip() {
		RandomSource random = RandomSource.create(7);
		int halves = 0;
		int tips = 0;
		for (int seed = 0; seed < 200; seed++) {
			KnappedShape shape = KnappedShape.raw(seed * 157L);
			KnappedShape other = null;
			for (int blow = 0; blow < 40 && other == null; blow++) {
				int x = blow % 2 == 0 ? 0 : KnappedShape.WIDTH - 1;
				while (!shape.has(x, 20)) {
					x += blow % 2 == 0 ? 1 : -1;
				}

				KnappedShape.Struck struck = shape.strike(x, 20, 3.0, true, blow);
				shape = struck.shape();
				other = struck.other();
			}

			for (KnappedShape half : new KnappedShape[]{shape, other}) {
				assertEquals(Made.NOTHING, half.made(), "a raw half, seed " + seed);
				halves++;
				for (int blow = 0; blow < 60 && half.made() == Made.NOTHING; blow++) {
					int[] spot = nextRough(half);
					if (spot == null) {
						break;
					}

					half = Flaker.BONE.strike(half, spot[0], spot[1], 0.0F, 0.85F, false, random).shape();
				}

				tips += half.made() == Made.ARROW_TIP ? 1 : 0;
			}
		}

		System.out.println("arrow tips: " + tips + " of " + halves);
		assertTrue(tips > halves * 0.9, tips + " of " + halves);
	}

	/** On flint, with bare legs. Whoever looks where to hit can do it with a stick, whoever just hits all around needs bone. */
	@Test
	void aStickIsUnwieldyButGoodEnough() {
		int stick = spearHeads(Flaker.STICK);
		int wildStick = wildSpearHeads(Flaker.STICK, 3);
		int wildBone = wildSpearHeads(Flaker.BONE, 2);
		System.out.println("spear heads out of 400: stick " + stick + ", bone " + spearHeads(Flaker.BONE) + ", hit all around: stick " + wildStick + ", bone " + wildBone);
		assertTrue(stick > 340, "stick " + stick);
		assertTrue(wildStick > 60 && wildStick < 220, "stick, all around " + wildStick);
		assertTrue(wildBone > wildStick * 3 / 2, "bone, all around " + wildBone);
	}

	/** Goes along both sides and the tip once, without looking. */
	private static int wildSpearHeads(final Flaker flaker, final int step) {
		RandomSource random = RandomSource.create(7);
		int heads = 0;
		for (int seed = 0; seed < 400; seed++) {
			KnappedShape shape = KnappedShape.raw(seed * 157L);
			for (int side = 0; side < 2; side++) {
				for (int y = 0; y < 34; y += step) {
					for (int i = 0; i < KnappedShape.WIDTH; i++) {
						int x = side == 0 ? KnappedShape.WIDTH - 1 - i : i;
						if (shape.isEdge(x, y)) {
							shape = flaker.strike(shape, x, y, 0.5F, 0.85F, random.nextFloat() < flaker.slips(0.35F), random).shape();
							break;
						}
					}
				}
			}

			heads += shape.made() == Made.SPEAR_HEAD ? 1 : 0;
		}

		return heads;
	}

	private static int spearHeads(final Flaker flaker) {
		RandomSource random = RandomSource.create(7);
		int heads = 0;
		for (int seed = 0; seed < 400; seed++) {
			KnappedShape shape = KnappedShape.raw(seed * 157L);
			for (int blow = 0; blow < 100 && shape.made() != Made.SPEAR_HEAD; blow++) {
				int[] spot = nextRough(shape);
				if (spot == null) {
					break;
				}

				KnappedShape.Struck struck = flaker.strike(shape, spot[0], spot[1], 0.5F, 0.85F, random.nextFloat() < flaker.slips(0.35F), random);
				if (struck.other() != null) {
					break;
				}

				shape = struck.shape();
			}

			heads += shape.made() == Made.SPEAR_HEAD ? 1 : 0;
		}

		return heads;
	}

	private static int[] nextRough(final KnappedShape shape) {
		for (int side = 0; side < 2; side++) {
			for (int y = 0; y < 34; y++) {
				for (int i = 0; i < KnappedShape.WIDTH / 2; i++) {
					int x = side == 0 ? KnappedShape.WIDTH - 1 - i : i;
					if (shape.isEdge(x, y) && shape.shade(x, y) < 0) {
						return new int[]{x, y};
					}
				}
			}
		}

		return null;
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
			for (int i = 0; i < 200_000 && shape.made() != Made.CRUMBS; i++) {
				int x = random.nextInt(KnappedShape.WIDTH);
				int y = random.nextInt(KnappedShape.HEIGHT);
				if (shape.isEdge(x, y)) {
					shape = shape.strike(x, y, 3.0 + 3.0 * random.nextDouble(), random.nextInt(8) == 0, i).shape();
				}
			}

			assertEquals(Made.CRUMBS, shape.made());
		}
	}
}
