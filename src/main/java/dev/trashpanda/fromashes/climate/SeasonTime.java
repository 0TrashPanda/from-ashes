package dev.trashpanda.fromashes.climate;

/**
 * A moment in the year.
 *
 * @param progress 0 at the start of the season, just under 1 at its end
 * @param day      day of the season, starting at 1
 * @param year     starting at 1
 */
public record SeasonTime(Season season, float progress, int day, int year) {
	public static final int TICKS_PER_DAY = 24_000;

	/** Pure calendar: the same clock always gives the same date. */
	public static SeasonTime at(final long clock, final int daysPerSeason, final Season first) {
		long seasonTicks = (long) daysPerSeason * TICKS_PER_DAY;
		long shifted = Math.max(0L, clock) + first.ordinal() * seasonTicks;
		long inSeason = shifted % seasonTicks;
		return new SeasonTime(
			Season.values()[(int) (shifted / seasonTicks % 4)],
			(float) inSeason / seasonTicks,
			(int) (inSeason / TICKS_PER_DAY) + 1,
			(int) (Math.max(0L, clock) / (seasonTicks * 4)) + 1
		);
	}

	/** How long until the next time that it is this day of a season, at the same time of day. Never 0, and never back. */
	public static long until(final long clock, final int daysPerSeason, final Season first, final Season season, final int day) {
		long year = 4L * daysPerSeason;
		long today = Math.max(0L, clock) / TICKS_PER_DAY + (long) first.ordinal() * daysPerSeason;
		long days = Math.floorMod((long) season.ordinal() * daysPerSeason + day - 1 - today, year);
		return (days == 0 ? year : days) * TICKS_PER_DAY;
	}

	/** Seasons since the start of spring, 0 to 4. */
	public float inYear() {
		return this.season.ordinal() + this.progress;
	}

	/** -1 in the middle of winter, 1 in the middle of summer. */
	public float warmth() {
		float yearProgress = this.inYear() / 4.0F;
		return (float) Math.sin((yearProgress - 0.125F) * Math.PI * 2.0);
	}
}
