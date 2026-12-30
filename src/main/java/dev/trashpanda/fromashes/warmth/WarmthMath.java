package dev.trashpanda.fromashes.warmth;

/** How warm a body gets, without the game. Body warmth runs from -1 (freezing) through 0 (comfortable) to 1 (overheated). */
public final class WarmthMath {
	/** Between these temperatures a dry, resting person stays comfortable. */
	static final float COMFORTABLE_FROM = 14.0F;
	static final float COMFORTABLE_TO = 27.0F;
	/** Degrees outside the comfortable range at which the body ends up at its limit. */
	private static final float DEADLY_COLD = 24.0F;
	private static final float DEADLY_HEAT = 18.0F;

	private static final float SHELTER = 5.0F;
	private static final float SOAKED = 11.0F;
	private static final float WORKING = 4.0F;
	/** Degrees that a storm takes away in the open. */
	private static final float STORM_CHILLS = 8.0F;
	/** Nobody minds less wind than this. */
	private static final float BREEZE = 0.3F;
	/** Degrees of clothing that no wind gets through: a full set of furs. */
	private static final float WINDPROOF = 20.0F;
	/** How much worse clothes work when they are soaked. */
	private static final float WET_CLOTHES = 0.7F;
	/** Seconds in which a body covers about two thirds of the way. Losing warmth is slow, a fire helps fast. */
	private static final float WORSENING = 240.0F;
	private static final float RECOVERING = 50.0F;

	private WarmthMath() {
	}

	/**
	 * How cold the wind makes the air, in degrees Celsius. In the heat it does nothing.
	 *
	 * @param wind what gets past the walls: 0 for none, 1 for a storm
	 */
	public static float inWind(final float air, final float wind, final float wetness, final float insulation) {
		float strength = Math.clamp((wind - BREEZE) / (1.0F - BREEZE), 0.0F, 1.0F);
		float cold = Math.clamp((COMFORTABLE_TO - air) / (COMFORTABLE_TO - COMFORTABLE_FROM), 0.0F, 1.0F);
		float getsThrough = Math.max(0.0F, 1.0F - kept(wetness, insulation) / WINDPROOF);
		return air - STORM_CHILLS * strength * cold * getsThrough;
	}

	private static float kept(final float wetness, final float insulation) {
		return insulation * (1.0F - WET_CLOTHES * wetness);
	}

	/**
	 * What the air feels like, in degrees Celsius.
	 *
	 * @param shelter    0 in the open, 1 with walls and a roof all around
	 * @param heat       degrees from fires nearby
	 * @param wetness    0 dry, 1 soaked
	 * @param insulation degrees kept in by clothing
	 * @param effort     0 at rest, 1 for running and hard work
	 */
	public static float feelsLike(final float air, final float shelter, final float heat, final float wetness, final float insulation, final float effort) {
		float felt = air - SOAKED * wetness + WORKING * effort;
		if (felt < COMFORTABLE_FROM) {
			// Walls and clothes hold warmth in, but never make you hot by themselves. Wet clothes hardly help.
			float kept = SHELTER * shelter + kept(wetness, insulation);
			felt = Math.min(COMFORTABLE_FROM, felt + kept);
		}

		// The wind takes much of a fire's heat away. You sit as close to it as you like, so it never overheats you either.
		float fire = heat * (0.65F + 0.35F * shelter);
		return felt < COMFORTABLE_TO ? Math.min(COMFORTABLE_TO, felt + fire) : felt;
	}

	/** The body warmth you end up with if you stay in this temperature. */
	public static float settlesAt(final float feelsLike) {
		if (feelsLike < COMFORTABLE_FROM) {
			return Math.max(-1.0F, (feelsLike - COMFORTABLE_FROM) / DEADLY_COLD);
		}

		return Math.clamp((feelsLike - COMFORTABLE_TO) / DEADLY_HEAT, 0.0F, 1.0F);
	}

	public static float warmthAfter(final float warmth, final float settlesAt, final float seconds) {
		boolean recovering = Math.abs(settlesAt) < Math.abs(warmth) || settlesAt * warmth < 0.0F;
		float share = 1.0F - (float) Math.exp(-seconds / (recovering ? RECOVERING : WORSENING));
		return Math.clamp(warmth + (settlesAt - warmth) * share, -1.0F, 1.0F);
	}

	/** Water soaks you within seconds, rain within a minute. Drying takes minutes, less in the heat of a fire. */
	public static float wetnessAfter(final float wetness, final boolean inWater, final boolean inRain, final float air, final float heat, final float seconds) {
		float change = inWater ? 1.0F / 4.0F : inRain ? 1.0F / 60.0F : -(1.0F + Math.max(0.0F, air + heat) / 10.0F) / 300.0F;
		return Math.clamp(wetness + change * seconds, 0.0F, 1.0F);
	}

	/** Degrees a source gives off at a distance in blocks. */
	public static float heatAt(final float strength, final double distance) {
		return strength * (float) Math.clamp((HEAT_REACH - distance) / (HEAT_REACH - 1.5), 0.0, 1.0);
	}

	static final double HEAT_REACH = 6.0;
}
