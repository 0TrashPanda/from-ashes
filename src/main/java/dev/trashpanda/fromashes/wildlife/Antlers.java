package dev.trashpanda.fromashes.wildlife;

/** What a stag has on its head. They fall off at the end of winter, one after the other, and grow back until the rut in autumn. */
public enum Antlers {
	NONE(0),
	/** Small and covered in skin. */
	BUD(0),
	VELVET(0),
	HARD(2),
	/** The right one has fallen off already. */
	ONE(1);

	private static final Antlers[] ALL = values();
	private static final float BUDS = 0.06F;
	private static final float GROWN = 0.2F;
	private static final float RUBBED = 0.4F;
	private static final float FIRST_FALLS = 0.92F;
	private static final float SECOND_FALLS = 0.93F;
	/** Not all on the same day: the last stag is this part of a year later than the first. */
	private static final float SPREAD = 0.04F;

	private final int worth;

	Antlers(final int worth) {
		this.worth = worth;
	}

	/** How many there are to have, alive or dead. */
	public int worth() {
		return this.worth;
	}

	/**
	 * @param year how much of the year is over, spring is at 0
	 * @param late 0 for the first stag, 1 for the last
	 */
	static Antlers at(final float year, final float late) {
		float own = year - late * SPREAD;
		if (own < 0.0F) {
			own += 1.0F;
		}

		if (own < BUDS || own >= SECOND_FALLS) {
			return NONE;
		}

		return own >= FIRST_FALLS ? ONE : own >= RUBBED ? HARD : own >= GROWN ? VELVET : BUD;
	}

	/** How many fall off when the one becomes the other, also when much time has passed in between. */
	static int fallen(final Antlers before, final Antlers after) {
		return Math.max(0, before.worth - after.worth);
	}

	static Antlers byNumber(final int number) {
		return ALL[Math.clamp(number, 0, ALL.length - 1)];
	}
}
