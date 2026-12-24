package dev.trashpanda.fromashes.climate;

/** The shape of the world's climate, without the game. North is towards negative Z. */
public final class ClimateMath {
	private static final int SEA_LEVEL = 63;

	private ClimateMath() {
	}

	/** -1 at the coldest line, 0 at the start, 1 at the hottest line. Repeats forever in both directions. */
	public static float latitude(final int z, final int blocksFromHotToCold) {
		return (float) Math.sin(Math.PI * z / blocksFromHotToCold);
	}

	/**
	 * Air temperature in degrees Celsius.
	 *
	 * @param seasonWarmth from {@link SeasonTime#warmth()}
	 * @param dayTime      ticks since sunrise
	 */
	public static float temperature(final float latitude, final float seasonWarmth, final int y, final long dayTime) {
		float day = 4.0F * (float) Math.sin(Math.PI * 2.0 * (dayTime - 2_000L) / SeasonTime.TICKS_PER_DAY);
		return dayAverage(latitude, seasonWarmth, y) + day;
	}

	/** What a whole day comes to: warmer than its night, colder than its noon. */
	public static float dayAverage(final float latitude, final float seasonWarmth, final int y) {
		// Seasons hardly exist in the hot south and are extreme in the cold north.
		float seasonSwing = 12.0F - 8.0F * latitude;
		return yearAverage(latitude, y) + seasonSwing * seasonWarmth;
	}

	/** Deep in a cave neither the season nor the time of day matters. */
	public static float yearAverage(final float latitude, final int y) {
		float height = Math.max(0, y - SEA_LEVEL) * 0.08F;
		return 10.0F + 18.0F * latitude - height;
	}

	/** Mixes the air outside with that of a cave, by the blocks of ground overhead. */
	public static float underground(final float outside, final float yearAverage, final int depth) {
		float share = Math.clamp((depth - 5) / 15.0F, 0.0F, 1.0F);
		return outside + (yearAverage - outside) * share;
	}
}
