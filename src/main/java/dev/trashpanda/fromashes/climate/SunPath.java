package dev.trashpanda.fromashes.climate;

/** Where the sun is, without the game. The warmth of a season comes from {@link SeasonTime#warmth()}. */
public final class SunPath {
	private static final int DAY = SeasonTime.TICKS_PER_DAY;
	private static final int NOON = DAY / 4;
	private static final float USUAL_TILT = 40.0F;
	private static final float TILT_SWING = 20.0F;
	/** How far the middle of the morning and of the evening move, in ticks. */
	private static final double SWING = 1_800.0;

	private SunPath() {
	}

	/** Degrees between the noon sun and the point straight overhead. Low in winter, high in summer. */
	public static float tilt(final float warmth) {
		return USUAL_TILT - TILT_SWING * warmth;
	}

	/** How far north the shadow of something one block tall ends, in blocks. It is the same all day. */
	public static float north(final float tilt) {
		return (float) Math.tan(Math.toRadians(tilt));
	}

	/**
	 * How far east that shadow ends. Negative is west, where shadows fall in the morning.
	 *
	 * @param angle degrees the sun has turned since noon
	 */
	public static float east(final float tilt, final float angle) {
		return (float) (Math.tan(Math.toRadians(angle)) / Math.cos(Math.toRadians(tilt)));
	}

	/** Sine of the height of the sun: 0 at the horizon, below that it is night. */
	public static float height(final float tilt, final float angle) {
		return (float) (Math.cos(Math.toRadians(angle)) * Math.cos(Math.toRadians(tilt)));
	}

	/** The time that the sky shows. Noon and midnight stay where they are; in winter morning and evening move towards noon. */
	public static long skyTime(final long clock, final float warmth) {
		long fromNoon = Math.floorMod(clock - NOON + DAY / 2, DAY) - DAY / 2;
		return clock - Math.round(SWING * warmth * Math.sin(2.0 * Math.PI * fromNoon / DAY));
	}

	/** The first tick of a day at which it is light enough to get up. Never before the day itself starts. */
	public static int wakeTime(final float warmth) {
		int dark = 0;
		int light = NOON;
		while (dark < light) {
			int middle = (dark + light) / 2;
			if (skyTime(middle, warmth) >= 0) {
				light = middle;
			} else {
				dark = middle + 1;
			}
		}

		return light;
	}
}
