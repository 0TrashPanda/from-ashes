package dev.trashpanda.fromashes.weather;

import dev.trashpanda.fromashes.climate.SeasonTime;

/**
 * What the weather wants to know about the time of the year and of the day.
 *
 * @param warmth from -1 in the middle of winter to 1 in the middle of summer
 * @param autumn from -1 in the middle of spring to 1 in the middle of autumn
 * @param day    ticks since sunrise
 */
public record YearDay(float warmth, float autumn, int day) {
	public static YearDay of(final SeasonTime time, final long clock) {
		float year = (time.season().ordinal() + time.progress()) / 4.0F;
		return new YearDay(time.warmth(), (float) Math.sin((year - 0.375F) * Math.PI * 2.0), (int) Math.floorMod(clock, SeasonTime.TICKS_PER_DAY));
	}

	/** Warm air rises in the afternoon and piles up into showers. 1 in the middle of the afternoon, 0 before dawn. */
	float heat() {
		return 0.5F + 0.5F * (float) Math.cos(Math.PI * 2.0 * (this.day - 9_000) / SeasonTime.TICKS_PER_DAY);
	}

	/** Mist lies from the end of the night until the sun has some strength. */
	float dawn() {
		int fromSunrise = this.day > SeasonTime.TICKS_PER_DAY / 2 ? this.day - SeasonTime.TICKS_PER_DAY : this.day;
		return WeatherPattern.smooth((fromSunrise + 4_500) / 3_000.0) * (1.0F - WeatherPattern.smooth((fromSunrise - 1_000) / 2_500.0));
	}
}
