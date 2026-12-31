package dev.trashpanda.fromashes.weather;

/**
 * How high the clouds hang and how thick they are. The one place that says so: the rules on the server, the rain that a player hears and
 * the clouds that are drawn all ask here, so they can never disagree. Only numbers in and out, no game needed.
 */
public final class CloudHeight {
	/** The underside of a white cloud over green lowland, halfway through a mild morning. */
	public static final float USUAL = RainLand.SEA + 200.0F;
	/** Blocks lower before dawn and higher in the afternoon. */
	private static final float HOUR = 14.0F;
	/** Blocks lower in the middle of winter and higher in the middle of summer. */
	private static final float SEASON = 10.0F;
	/** Blocks between the driest and the wettest air. */
	private static final float DAMP = 45.0F;
	private static final float USUAL_MOISTURE = 0.45F;
	/** Blocks that it drifts up and down by itself, in patches some kilometres wide. */
	private static final float DRIFT = 14.0F;
	/** Clouds are lifted by this share of the height of the land, but never by more than the most. So the highest summits stand above them. */
	private static final float LIFTED = 0.55F;
	private static final float MOST_LIFTED = 110.0F;

	/** Blocks that the underside sinks when the sky closes, and once more when it rains. */
	private static final float CLOSED_SINKS = 6.0F;
	private static final float RAIN_SINKS = 10.0F;

	private static final float THIN = 6.0F;
	private static final float CLOSED_THICK = 14.0F;
	private static final float RAIN_THICK = 110.0F;
	private static final float THUNDER_THICK = 120.0F;

	/** The tops of a rain cloud are never lower than this share of the thickness, so the last drops end inside of it. */
	public static final float LOWEST_TOP = 0.42F;
	/** How far rags hang below the underside, at most. */
	public static final float RAGS = 14.0F;
	/** Shares of the thickness between which the last drops are found. Everything above is dry, also between the towers. */
	private static final float RAIN_UNTIL = 0.10F;
	private static final float DRY_FROM = 0.35F;

	/** No cloud is ever lower, so nothing below has to ask. */
	public static final float LOWEST = USUAL - HOUR - SEASON - DAMP * (1.0F - USUAL_MOISTURE) - DRIFT - CLOSED_SINKS - RAIN_SINKS;

	private CloudHeight() {
	}

	/**
	 * The underside of clouds that bring no rain.
	 *
	 * @param land     the height of the land, high land close by included
	 * @param moisture of the air, 0 to 1
	 * @param drift    slow noise, -1 to 1
	 */
	static float fair(final double land, final double moisture, final YearDay moment, final double drift) {
		double over = Math.max(0.0, land - RainLand.SEA);
		double lifted = MOST_LIFTED * (1.0 - Math.exp(-LIFTED * over / MOST_LIFTED));
		return (float) (USUAL + lifted + HOUR * (2.0F * moment.heat() - 1.0F) + SEASON * moment.warmth() - DAMP * (moisture - USUAL_MOISTURE) + DRIFT * Math.clamp(drift, -1.0, 1.0));
	}

	/** The underside. Rags hang some blocks lower. */
	static float base(final float fair, final float cover, final float rain) {
		return fair - CLOSED_SINKS * WeatherPattern.smooth((cover - 0.5F) / 0.5F) - RAIN_SINKS * WeatherPattern.smooth(rain / 0.5F);
	}

	/** From the underside to the highest tower. */
	static float thickness(final float cover, final float rain, final float thunder) {
		return THIN + CLOSED_THICK * WeatherPattern.smooth((cover - 0.5F) / 0.5F) + RAIN_THICK * WeatherPattern.smooth(rain / 0.6F) + THUNDER_THICK * Math.clamp(thunder, 0.0F, 1.0F);
	}

	/** How much of the rain or snow of a place falls at a height: all of it below the cloud and nothing above. */
	static float falls(final double y, final float base, final float thickness) {
		return 1.0F - WeatherPattern.smooth(((y - base) / thickness - RAIN_UNTIL) / (DRY_FROM - RAIN_UNTIL));
	}
}
