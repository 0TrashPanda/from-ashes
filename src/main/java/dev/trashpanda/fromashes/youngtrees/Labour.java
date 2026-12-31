package dev.trashpanda.fromashes.youngtrees;

/**
 * How much work a young tree is, and what it gives. All first guesses, to tune while playing: about a minute with a shard for a tall one, twenty seconds
 * with an axe. How long a shard lasts is {@link dev.trashpanda.fromashes.core.CuttingTools#SHARD_LASTS}.
 */
final class Labour {
	/** Between two strokes. Holding the button is as fast as clicking. */
	static final int TICKS_PER_STROKE = 12;
	/** What one stroke does. */
	static final int EDGE = 1;
	static final int AXE = 4;
	/** For each step of the notch, and each block that the tree is tall. */
	private static final int NOTCH = 2;
	/** For one block of the tree that lies there. */
	static final int BRANCHES = 7;
	/** Twice for each cut between two poles: halfway, and through. */
	static final int CUT = 6;
	/** By hand. */
	static final int BARK = 3;
	/** In ticks. After a step is done, so that whoever holds the button does not begin the next one before they see it. */
	static final int REST = 12;

	/** In ticks, from the last cut until it lies on flat ground. */
	static final int FALLS = 22;
	/** In ticks, for what hangs over a crack to come down as well. */
	static final int PIVOTS = 9;
	/** In ticks, for its standing leaves to give way to those that lie there. */
	static final int SETTLES = 7;
	/** How much a trunk stands before it cracks over an edge, times its thickness three times over. Twice as thick, eight times as strong. */
	static final double TOUGH = 0.35;
	/** The leaves and twigs on each block of it, against a trunk of four pixels, which weighs one. */
	static final double CROWN_WEIGHS = 2.0;
	/** Whoever stands right in its way, in half hearts. */
	static final float HURTS = 3.0F;

	/** What the branches give, all together 10 to 12 sticks for a tall one. */
	static final int FOOT_STICKS = 2;
	static final int STEM_STICKS = 2;
	/** Some have one more. */
	static final int STEM_STICKS_SPREAD = 2;
	static final int TOP_STICKS = 4;
	static final int TOP_LEAVES = 2;
	static final int RODS = 3;
	/** Handfuls of chips around the stump. */
	static final int CHIPS = 2;

	private Labour() {
	}

	static int notch(final int height) {
		return NOTCH * height;
	}

	/** Strokes from a standing tree to the last pole, with the bark left on. */
	static int strokes(final int height, final int strength) {
		// The last pole has nothing left to be cut from, and is only picked up.
		return Strain.CUTS * times(notch(height), strength) + height * times(BRANCHES, strength) + (height - 1) * 2 * times(CUT, strength) + 1;
	}

	private static int times(final int work, final int strength) {
		return (work + strength - 1) / strength;
	}
}
