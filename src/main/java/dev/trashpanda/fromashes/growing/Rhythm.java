package dev.trashpanda.fromashes.growing;

import java.util.List;

/**
 * The year of a plant. The date alone decides, so ground that nobody visited is never behind.
 *
 * @param phases  in the order of the year. The last one goes on into the new year.
 * @param coldest year average in degrees below which it only rests
 * @param hottest the same for places that are too hot for it
 */
public record Rhythm(List<Phase> phases, float coldest, float hottest) {
	private static final float ANY = 100.0F;

	/** @param from in seasons since the start of spring, 0 to 4 */
	public record Phase(float from, Stage stage) {
	}

	/** For plants that only grow wild where it suits them anyway. */
	public static Rhythm of(final Phase... phases) {
		return new Rhythm(List.of(phases), -ANY, ANY);
	}

	public static Phase from(final double season, final Stage stage) {
		return new Phase((float) season, stage);
	}

	/** Bears nothing where the year is colder or hotter than this on average. */
	public Rhythm between(final float cold, final float hot) {
		return new Rhythm(this.phases, cold, hot);
	}

	public boolean suits(final float yearAverage) {
		return yearAverage >= this.coldest && yearAverage <= this.hottest;
	}

	/** What the date says, for a plant nobody touched. */
	public Stage at(final float moment, final float yearAverage) {
		if (!this.suits(yearAverage)) {
			return Stage.RESTING;
		}

		Stage stage = this.phases.getLast().stage();
		for (Phase phase : this.phases) {
			if (moment >= phase.from()) {
				stage = phase.stage();
			}
		}

		return stage;
	}

	/** The same, but what was picked stays gone until this harvest is over. */
	public Stage after(final Stage now, final float moment, final float yearAverage) {
		Stage date = this.at(moment, yearAverage);
		return now == Stage.PICKED && date.isPickable() ? Stage.PICKED : date;
	}
}
