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

	/** A word for land with this average over the year. */
	static String land(final float yearAverage) {
		return yearAverage < 1.0F ? "cold" : yearAverage < 7.0F ? "cool" : yearAverage < 15.0F ? "mild" : yearAverage < 22.0F ? "warm" : "hot";
	}

	/** Mixes the air outside with that of a cave, by the blocks of ground overhead. */
	public static float underground(final float outside, final float yearAverage, final int depth) {
		float share = Math.clamp((depth - 5) / 15.0F, 0.0F, 1.0F);
		return outside + (yearAverage - outside) * share;
	}

	/** Smooth noise, 0 to 1, with patches of about the given width. */
	public static float patch(final int x, final int z, final float size) {
		int cellX = (int) Math.floor(x / size);
		int cellZ = (int) Math.floor(z / size);
		float alongX = smooth(x / size - cellX);
		float alongZ = smooth(z / size - cellZ);
		float north = mix(alongX, random(cellX, cellZ), random(cellX + 1, cellZ));
		return mix(alongZ, north, mix(alongX, random(cellX, cellZ + 1), random(cellX + 1, cellZ + 1)));
	}

	/** 0 to 1, always the same for the same place. */
	public static float random(final int x, final int z) {
		int hash = x * 73_428_767 ^ z * 91_227_153;
		hash = (hash ^ hash >>> 16) * 0x85EBCA6B;
		hash = (hash ^ hash >>> 13) * 0xC2B2AE35;
		return ((hash ^ hash >>> 16) >>> 8) / (float) (1 << 24);
	}

	private static float smooth(final float along) {
		return along * along * (3.0F - 2.0F * along);
	}

	private static float mix(final float along, final float from, final float to) {
		return from + along * (to - from);
	}
}
