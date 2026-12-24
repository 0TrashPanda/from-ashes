package dev.trashpanda.fromashes.tally;

/**
 * Work on one notch. Holding use repeats every four ticks, and each time is a stroke.
 *
 * @param strokes since the button was pressed
 * @param last    game time of the last one
 */
record Carving(int strokes, long last) {
	static final Carving NONE = new Carving(0, Long.MIN_VALUE / 2);
	/** Just over a second and a half. A notch cannot be undone, so it should not happen by accident. */
	static final int STROKES = 9;
	/** After this many ticks without a stroke the button must have been let go. */
	static final int PAUSE = 10;
	/** Packets do not arrive evenly, but anything closer together than this is not a stroke. */
	private static final int SHORTEST = 3;

	Carving stroke(final long now) {
		if (now - this.last > PAUSE) {
			return new Carving(1, now);
		}

		return now - this.last < SHORTEST ? this : new Carving(this.strokes + 1, now);
	}

	boolean begins() {
		return this.strokes == 1;
	}

	/** True for one stroke only: holding on does not cut a second notch. */
	boolean cutsNotch() {
		return this.strokes == STROKES;
	}

	boolean over() {
		return this.strokes > STROKES;
	}
}
