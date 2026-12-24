package dev.trashpanda.fromashes.land;

/**
 * Turns the shape of the {@link Land} into the numbers vanilla picks biomes by, so that its biomes land where they belong: peaks on
 * summits, meadows on high ground, swamps in wet lowlands. The thresholds are those of vanilla's overworld. Does not touch Minecraft.
 */
final class LandClimate {
	/** Where the coast, the near, middle and far inland of vanilla begin. */
	private static final double[] INLAND = {-0.60, -0.22, 0.0, 0.015, 0.12, 0.45, 1.0};
	private static final double[] CONTINENTS = {-1.05, -0.455, -0.19, -0.11, 0.03, 0.30, 0.95};
	/** From lowland to the highest ranges, in blocks above the sea. */
	private static final double[] HEIGHT = {0.0, 25.0, 70.0, 110.0, 170.0, 190.0, 260.0};
	/** From -0.375 down vanilla knows only snow and bare peaks, so that has to wait until it is cold enough. Below it are meadows and forests. */
	private static final double[] EROSION = {0.30, 0.15, -0.10, -0.30, -0.33, -0.50, -0.85};

	private LandClimate() {
	}

	static double continents(final Land.Place place) {
		return along(place.inland, INLAND, CONTINENTS);
	}

	static double erosion(final Land.Place place) {
		double above = place.height - Land.SEA;
		if (above < 7.0 && place.aside < 0.6 && place.variety > 0.25 && place.river < 0.05) {
			// Wet ground on the floor of a valley.
			return 0.7;
		}

		return along(above, HEIGHT, EROSION) + 0.12 * place.variety * (1.0 - Land.ramp(above, 70.0, 130.0));
	}

	/** Close to 0 is a river, a third of the way is a slope, two thirds a peak. Which side of 0 only changes the kind of forest or meadow. */
	static double ridges(final Land.Place place) {
		double side = place.variety < 0.0 ? -1.0 : 1.0;
		if (place.river > 0.25) {
			return 0.0;
		}

		double above = place.height - Land.SEA;
		double low = 0.08 + 0.4 * Math.abs(place.variety);
		double high = 0.12 + 0.54 * Land.smooth(Land.ramp(place.crest, 0.15, 0.7));
		double mountain = Land.ramp(above, 30.0, 90.0);
		return side * (low + (high - low) * mountain);
	}

	/**
	 * The air gets colder by 0.08 degrees for each block, and 0.8 on vanilla's scale is worth 18 degrees. That would be 0.0036 for a block,
	 * but vanilla's cold biomes keep their snow all year, and where the year is just below 0 on average the summer still melts it.
	 */
	static double cooling(final Land.Place place) {
		return Math.max(0.0, place.height - Land.SEA) * 0.0024;
	}

	/** Good places are low and dry, at the lower end of a river, away from the open coast. */
	static double start(final Land.Place place) {
		double above = place.height - Land.SEA;
		double dry = Land.ramp(above, 1.0, 4.0) * (1.0 - Land.ramp(above, 14.0, 40.0));
		double nearRiver = 1.0 - Land.ramp(place.aside, 0.05, 0.5);
		double inland = Land.ramp(place.inland, 0.02, 0.06) * (1.0 - Land.ramp(place.inland, 0.10, 0.30));
		return place.river > 0.05 ? 0.0 : dry * (0.4 + 0.3 * nearRiver + 0.3 * inland);
	}

	private static double along(final double value, final double[] from, final double[] to) {
		if (value <= from[0]) {
			return to[0];
		}

		for (int i = 1; i < from.length; i++) {
			if (value < from[i]) {
				return to[i - 1] + (to[i] - to[i - 1]) * (value - from[i - 1]) / (from[i] - from[i - 1]);
			}
		}

		return to[to.length - 1];
	}
}
