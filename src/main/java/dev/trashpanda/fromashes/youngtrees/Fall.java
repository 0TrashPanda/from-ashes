package dev.trashpanda.fromashes.youngtrees;

import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Where a tree comes to lie: away from who cut it. What is weak breaks under it, and what is strong stops it.
 *
 * @param to     the way it falls
 * @param rests  for each piece from its foot to its top, how much higher it lies than the foot stood. {@link #OFF}: that piece breaks off
 * @param breaks what it knocks down on its way
 * @param angle  how far it tips over before something stops it. 1 is flat on the ground
 */
record Fall(Direction to, List<Integer> rests, List<Cell> breaks, float angle) {
	static final int OFF = Integer.MIN_VALUE;
	/** It lies best as high as it stood, or a step lower or higher. */
	private static final int[] HEIGHTS = {0, -1, 1, -2};
	/** From something stronger than itself its broken end falls no deeper than this. */
	private static final int DEEPEST = -3;

	/** So many blocks out from the stump, and up from its foot. */
	record Cell(int out, int up) {
	}

	/** What a falling tree meets. */
	enum Thing {
		/** Air, and plants that lie flat under it. */
		FREE,
		/** Branches of other trees bend aside, but it cannot come to rest in them. */
		BENDS,
		/** It breaks, as long as the tree has weight left. */
		WEAK,
		STRONG
	}

	/** The land around the foot. */
	interface Ground {
		Thing at(Direction to, int out, int up);

		/** Whether something can lie on top of this. */
		boolean carries(Direction to, int out, int up);

		/** Whether a roof or the like goes on beside this, so that something hangs in the hole that it broke. */
		boolean goesOn(Direction to, int out, int up);
	}

	/** @param force how many weak things it can break */
	static Fall find(final Direction away, final int length, final int force, final Ground ground) {
		Fall straight = along(away, length, force, ground);
		if (2 * straight.lying() >= length) {
			return straight;
		}

		// It strikes something high and strong, and slides off it to the side.
		for (Direction side : new Direction[]{away.getClockWise(), away.getCounterClockWise()}) {
			Fall aside = along(side, length, force, ground);
			if (aside.lying() == length) {
				return aside;
			}
		}

		return straight;
	}

	/** How many pieces stay whole. */
	int lying() {
		return (int) this.rests.stream().filter(rest -> rest != OFF).count();
	}

	/** That way, whatever stands there. */
	static Fall along(final Direction to, final int length, final int force, final Ground ground) {
		for (int up : HEIGHTS) {
			Fall whole = whole(to, length, up, force, ground, true);
			if (whole != null) {
				return whole;
			}
		}

		// It may hang over a hole.
		Fall over = whole(to, length, 0, force, ground, false);
		return over == null ? broken(to, length, force, ground) : over;
	}

	/** How high the tree reaches at this distance while it tips over. */
	private static int reach(final int length, final int out) {
		return Mth.floor(Math.sqrt(length * length - out * out));
	}

	/** In one piece. Null where that does not go. At least half of it has to lie on something. */
	private static @Nullable Fall whole(final Direction to, final int length, final int up, final int force, final Ground ground, final boolean lies) {
		List<Cell> breaks = new ArrayList<>();
		int carried = 0;
		for (int out = 1; out <= length; out++) {
			for (int at = Math.max(up, reach(length, out)); at >= up; at--) {
				Thing thing = ground.at(to, out, at);
				if (thing == Thing.STRONG || thing == Thing.BENDS && at == up || thing == Thing.WEAK && breaks.size() == force) {
					return null;
				}

				if (thing == Thing.WEAK) {
					breaks.add(new Cell(out, at));
				}
			}

			carried += ground.carries(to, out, up - 1) ? 1 : 0;
		}

		if (lies && 2 * carried < length) {
			return null;
		}

		Integer[] rests = new Integer[length];
		Arrays.fill(rests, up);
		return new Fall(to, List.of(rests), breaks, 1.0F);
	}

	/** Over something strong it breaks, and every piece comes to rest by itself. Behind something high and strong it does not come at all. */
	private static Fall broken(final Direction to, final int length, final int force, final Ground ground) {
		List<Cell> breaks = new ArrayList<>();
		List<Integer> rests = new ArrayList<>();
		float slope = 0.0F;
		for (int out = 1; out <= length; out++) {
			int at = Math.max(reach(length, out), Mth.ceil(slope * out));
			if (slope >= 1.0F || ground.at(to, out, at) == Thing.STRONG) {
				slope = Math.max(slope, (at + 1.0F) / out);
				rests.add(OFF);
				continue;
			}

			boolean broke = false;
			int rest = OFF;
			while (at >= DEEPEST) {
				if (ground.at(to, out, at) == Thing.WEAK) {
					breaks.add(new Cell(out, at));
					broke = true;
					// An eave right above the stump does not hold it.
					if (at < out && ground.goesOn(to, out, at)) {
						rest = at;
						break;
					}
				}

				Thing below = ground.at(to, out, at - 1);
				if (below == Thing.STRONG || below == Thing.WEAK && (broke || breaks.size() == force)) {
					rest = at;
					break;
				}

				at--;
			}

			if (rest != OFF && ground.at(to, out, rest) == Thing.BENDS) {
				rest = OFF;
			}

			if (rest != OFF && rest > 0) {
				slope = Math.max(slope, (float) rest / out);
			}

			rests.add(slope >= 1.0F ? OFF : rest);
		}

		return new Fall(to, List.copyOf(rests), breaks, 1.0F - (float) Math.atan(slope) / Mth.HALF_PI);
	}
}
