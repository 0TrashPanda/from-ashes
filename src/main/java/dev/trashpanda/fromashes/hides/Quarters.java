package dev.trashpanda.fromashes.hides;

import java.util.function.Predicate;

/**
 * How work goes over a large hide, which hangs in four quarters: lower left, lower right, upper left, upper right.
 * You work on the quarter in front of you, and when that is done on the next, so holding on in one place does it all.
 */
final class Quarters {
	static final int COUNT = 4;
	/** One large hide is worth so many small ones, in what it costs as well as in what it gives. */
	static final int WORTH = 3;
	/** Per quarter, so that a side takes as long as it does on three small hides. */
	private static final int STROKES = HideStage.STROKES * WORTH / COUNT;
	private static final int LOOSE_STROKES = HideStage.LOOSE_STROKES * WORTH / COUNT;

	private Quarters() {
	}

	static boolean isRight(final int quarter) {
		return (quarter & 1) != 0;
	}

	static boolean isUpper(final int quarter) {
		return (quarter & 2) != 0;
	}

	static int of(final boolean right, final boolean upper) {
		return (right ? 1 : 0) + (upper ? 2 : 0);
	}

	/** The quarter you point at if there is something to do, or else one next to it, or -1. */
	static <T> int next(final T[] quarters, final int at, final Predicate<T> toDo) {
		for (int away = 0; away < COUNT; away++) {
			if (toDo.test(quarters[at ^ away])) {
				return at ^ away;
			}
		}

		return -1;
	}

	static <T> int count(final T[] quarters, final Predicate<T> which) {
		int count = 0;
		for (T quarter : quarters) {
			count += which.test(quarter) ? 1 : 0;
		}

		return count;
	}

	static <T> boolean all(final T[] quarters, final Predicate<T> which) {
		return count(quarters, which) == COUNT;
	}

	static <T> boolean any(final T[] quarters, final Predicate<T> which) {
		return count(quarters, which) > 0;
	}

	/** Three handfuls do four quarters: the last one gets what is left on your hands. */
	static boolean spreadsOverTheRest(final int untouched) {
		return untouched <= COUNT - WORTH;
	}

	static int strokes(final HideStage stage) {
		return stage == HideStage.LOOSENED ? LOOSE_STROKES : STROKES;
	}

	/** What the hide asks for now, as the name of a message. */
	static String whatNext(final HideStage[] stages) {
		if (any(stages, stage -> stage == HideStage.RAW)) {
			return "raw";
		} else if (all(stages, stage -> stage == HideStage.FLESHED)) {
			return "fleshed";
		} else if (all(stages, stage -> stage == HideStage.BARE)) {
			return "bare";
		} else if (any(stages, stage -> stage.dried() != null)) {
			return "rub_on";
		}

		return any(stages, stage -> stage == HideStage.FLESHED) ? "half_bare" : "loose_already";
	}
}
